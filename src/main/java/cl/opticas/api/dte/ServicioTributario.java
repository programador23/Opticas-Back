package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.dte.dto.EstadoTributarioDto;
import cl.opticas.api.dte.dto.SolicitudDatosTributarios;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Estado tributario de la optica: datos del emisor, certificado y folios.
 *
 * <p>La optica puede operar sin estar configurada: el sistema avisa y ofrece
 * un documento interno sin validez tributaria. Solo se bloquea la emision de
 * boletas reales.
 */
@Service
public class ServicioTributario {

    private final DatosTributariosRepositorio datosRepositorio;
    private final CertificadoEmisorRepositorio certificadoRepositorio;
    private final FolioCafRepositorio folioRepositorio;
    private final ServicioCertificados servicioCertificados;
    private final ConfiguracionSimpleApi simpleApi;

    public ServicioTributario(DatosTributariosRepositorio datosRepositorio,
                              CertificadoEmisorRepositorio certificadoRepositorio,
                              FolioCafRepositorio folioRepositorio,
                              ServicioCertificados servicioCertificados,
                              ConfiguracionSimpleApi simpleApi) {
        this.datosRepositorio = datosRepositorio;
        this.certificadoRepositorio = certificadoRepositorio;
        this.folioRepositorio = folioRepositorio;
        this.servicioCertificados = servicioCertificados;
        this.simpleApi = simpleApi;
    }

    @Transactional(readOnly = true)
    public EstadoTributarioDto estado(Long opticaId) {
        DatosTributarios datos = datosRepositorio.findById(opticaId).orElse(null);
        CertificadoEmisor certificado = certificadoRepositorio.findById(opticaId).orElse(null);
        List<FolioCaf> folios = folioRepositorio
                .findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(
                        opticaId, DocumentoTributario.BOLETA_ELECTRONICA);

        EstadoTributarioDto.Folios resumenFolios = folios.isEmpty()
                ? EstadoTributarioDto.Folios.vacio()
                : new EstadoTributarioDto.Folios(
                        folios.stream().mapToLong(FolioCaf::disponibles).sum(),
                        folios.get(0).getFolioDesde(),
                        folios.get(folios.size() - 1).getFolioHasta(),
                        folios.get(0).getFolioActual(),
                        ServicioFolios.UMBRAL_AVISO);

        String motivo = motivoBloqueo(datos, certificado, resumenFolios);
        return new EstadoTributarioDto(
                datos != null && certificado != null,
                motivo == null,
                motivo,
                EstadoTributarioDto.Datos.de(datos),
                EstadoTributarioDto.Certificado.de(certificado),
                resumenFolios);
    }

    /**
     * Devuelve el motivo por el que no se puede emitir, o nulo si esta todo
     * listo. El orden importa: primero lo que el usuario debe configurar.
     */
    private String motivoBloqueo(DatosTributarios datos, CertificadoEmisor certificado,
                                 EstadoTributarioDto.Folios folios) {
        if (!simpleApi.configurado()) {
            return "La emision de boletas no esta habilitada en la plataforma";
        }
        if (datos == null) {
            return "Faltan los datos tributarios de la optica";
        }
        if (!datos.isBoletasHabilitadas()) {
            return "Las boletas electronicas estan desactivadas en Ajustes";
        }
        if (certificado == null) {
            return "Falta el certificado digital";
        }
        if (certificado.getVenceEn() != null
                && certificado.getVenceEn().isBefore(LocalDate.now())) {
            return "El certificado digital esta vencido";
        }
        if (folios.disponibles() <= 0) {
            return "No quedan folios disponibles. Descargue un nuevo CAF del SII";
        }
        // El interruptor solo declara la intencion. Para emitir de verdad hace
        // falta una boleta de prueba aceptada por el SII: sin ella se consumen
        // folios reales que el SII rechazaria.
        if (!datos.isBoletasVerificadas()) {
            return "Falta la prueba de emision. Genere una boleta de prueba y "
                    + "confirme que el SII la acepta";
        }
        return null;
    }

    @Transactional
    public EstadoTributarioDto guardarDatos(Long opticaId, SolicitudDatosTributarios solicitud) {
        DatosTributarios datos = datosRepositorio.findById(opticaId)
                .orElseGet(DatosTributarios::new);
        datos.setOpticaId(opticaId);
        datos.setRazonSocial(solicitud.razonSocial().trim());
        datos.setGiroSii(solicitud.giroSii().trim());
        datos.setActeco(solicitud.acteco());
        datos.setCodigoSucursal(solicitud.codigoSucursal() == null ? 1 : solicitud.codigoSucursal());
        datos.setDireccion(solicitud.direccion().trim());
        datos.setComuna(solicitud.comuna().trim());
        if (solicitud.boletasCertificadas() != null) {
            boolean antes = datos.isBoletasCertificadas();
            datos.setBoletasCertificadas(solicitud.boletasCertificadas());
            if (!antes && solicitud.boletasCertificadas()) {
                datos.setCertificadoEn(LocalDateTime.now());
            }
        }
        if (solicitud.boletasHabilitadas() != null) {
            datos.setBoletasHabilitadas(solicitud.boletasHabilitadas());
        }
        datos.setActualizadaEn(LocalDateTime.now());
        datosRepositorio.save(datos);
        return estado(opticaId);
    }

    @Transactional(readOnly = true)
    public DatosTributarios datosObligatorios(Long opticaId) {
        return datosRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.solicitudInvalida(
                        "Configure los datos tributarios antes de emitir boletas"));
    }

    @Transactional(readOnly = true)
    public void exigirPuedeEmitir(Long opticaId) {
        EstadoTributarioDto estado = estado(opticaId);
        if (!estado.puedeEmitir()) {
            throw ApiException.solicitudInvalida(estado.motivo());
        }
    }

    @Transactional(readOnly = true)
    public boolean certificadoVigente(Long opticaId) {
        return servicioCertificados.existe(opticaId);
    }
}
