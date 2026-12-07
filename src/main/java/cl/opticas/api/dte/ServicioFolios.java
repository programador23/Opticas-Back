package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Reserva de folios del SII.
 *
 * <p>El folio se toma con bloqueo pesimista: dos emisiones simultaneas no
 * pueden usar el mismo numero. Si el rango se agota, se desactiva y se pide
 * un CAF nuevo.
 */
@Service
public class ServicioFolios {

    /** Aviso cuando quedan pocos folios, para alcanzar a descargar otro CAF. */
    static final long UMBRAL_AVISO = 10;

    private final FolioCafRepositorio repositorio;
    private final ServicioCertificados servicioCertificados;
    private final ClienteSimpleApi clienteSimpleApi;
    private final ConfiguracionSimpleApi simpleApi;
    private final cl.opticas.api.opticas.OpticaRepositorio opticaRepositorio;

    public ServicioFolios(FolioCafRepositorio repositorio,
                          ServicioCertificados servicioCertificados,
                          ClienteSimpleApi clienteSimpleApi,
                          ConfiguracionSimpleApi simpleApi,
                          cl.opticas.api.opticas.OpticaRepositorio opticaRepositorio) {
        this.repositorio = repositorio;
        this.servicioCertificados = servicioCertificados;
        this.clienteSimpleApi = clienteSimpleApi;
        this.simpleApi = simpleApi;
        this.opticaRepositorio = opticaRepositorio;
    }

    private String rutEmpresa(Long opticaId) {
        return opticaRepositorio.findById(opticaId)
                .map(cl.opticas.api.opticas.Optica::getRutEmpresa)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
    }

    /**
     * Reserva el proximo folio disponible y lo devuelve. Debe llamarse dentro
     * de la transaccion de emision: si el envio al SII falla, el folio se
     * libera con el rollback.
     */
    @Transactional
    public long reservarSiguiente(Long opticaId, Integer tipoDte) {
        List<FolioCaf> rangos = repositorio.bloqueadosDisponibles(opticaId, tipoDte);
        if (rangos.isEmpty()) {
            throw ApiException.solicitudInvalida(
                    "No quedan folios disponibles. Descargue un nuevo CAF del SII");
        }
        FolioCaf rango = rangos.get(0);
        long folio = rango.getFolioActual();
        rango.setFolioActual(folio + 1);
        if (rango.getFolioActual() > rango.getFolioHasta()) {
            rango.setActivo(false);
        }
        repositorio.save(rango);
        return folio;
    }

    @Transactional(readOnly = true)
    public long disponibles(Long opticaId, Integer tipoDte) {
        return repositorio
                .findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(opticaId, tipoDte)
                .stream().mapToLong(FolioCaf::disponibles).sum();
    }

    @Transactional(readOnly = true)
    public boolean quedanPocos(Long opticaId, Integer tipoDte) {
        long disponibles = disponibles(opticaId, tipoDte);
        return disponibles > 0 && disponibles <= UMBRAL_AVISO;
    }

    /**
     * XML del CAF que cubre el folio reservado. SimpleAPI lo necesita para
     * timbrar el documento.
     */
    @Transactional(readOnly = true)
    public byte[] cafVigente(Long opticaId, Integer tipoDte) {
        return repositorio
                .findFirstByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(opticaId, tipoDte)
                .map(FolioCaf::getXmlCaf)
                .orElseThrow(() -> ApiException.solicitudInvalida(
                        "No hay CAF disponible para timbrar el documento"));
    }

    @Transactional
    public FolioCaf registrar(Long opticaId, Integer tipoDte, long desde, long hasta,
                              byte[] xmlCaf, String ambiente) {
        if (hasta < desde) {
            throw ApiException.solicitudInvalida("El rango de folios es invalido");
        }
        FolioCaf rango = new FolioCaf();
        rango.setOpticaId(opticaId);
        rango.setTipoDte(tipoDte);
        rango.setFolioDesde(desde);
        rango.setFolioHasta(hasta);
        rango.setFolioActual(desde);
        rango.setXmlCaf(xmlCaf);
        rango.setAmbiente(ambiente);
        rango.setActivo(true);
        return repositorio.save(rango);
    }

    /**
     * Descarga un CAF nuevo desde el SII y lo deja listo para usar.
     *
     * <p>El SII entrega un rango por vez: si ya hay folios disponibles se
     * rechaza, para no acumular rangos que despues se solapan.
     */
    @Transactional
    public FolioCaf descargarDelSii(Long opticaId, Integer tipoDte, int cantidad) {
        if (disponibles(opticaId, tipoDte) > 0) {
            throw ApiException.conflicto(
                    "Todavia quedan folios disponibles. Use el rango actual antes de descargar otro.");
        }
        byte[] certificado = servicioCertificados.archivoDescifrado(opticaId);
        String clave = servicioCertificados.claveDescifrada(opticaId);
        ClienteSimpleApi.CafDescargado caf = clienteSimpleApi
                .descargarCaf(tipoDte, cantidad, certificado, clave, rutEmpresa(opticaId));
        return registrar(opticaId, tipoDte, caf.folioDesde(), caf.folioHasta(),
                caf.xml().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                simpleApi.ambiente());
    }
}
