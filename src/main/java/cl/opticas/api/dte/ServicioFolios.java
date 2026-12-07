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
    static final long UMBRAL_AVISO = 50;

    private final FolioCafRepositorio repositorio;

    public ServicioFolios(FolioCafRepositorio repositorio) {
        this.repositorio = repositorio;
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
}
