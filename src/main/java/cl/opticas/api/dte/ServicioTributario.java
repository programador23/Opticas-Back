package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.dte.dto.EstadoTributarioDto;
import cl.opticas.api.dte.dto.SolicitudDatosTributarios;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.suscripciones.ServicioSuscripciones;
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
    private final ServicioSuscripciones servicioSuscripciones;
    private final OpticaRepositorio opticaRepositorio;

    public ServicioTributario(DatosTributariosRepositorio datosRepositorio,
                              CertificadoEmisorRepositorio certificadoRepositorio,
                              FolioCafRepositorio folioRepositorio,
                              ServicioCertificados servicioCertificados,
                              ConfiguracionSimpleApi simpleApi,
                              ServicioSuscripciones servicioSuscripciones,
                              OpticaRepositorio opticaRepositorio) {
        this.datosRepositorio = datosRepositorio;
        this.certificadoRepositorio = certificadoRepositorio;
        this.folioRepositorio = folioRepositorio;
        this.servicioCertificados = servicioCertificados;
        this.simpleApi = simpleApi;
        this.servicioSuscripciones = servicioSuscripciones;
        this.opticaRepositorio = opticaRepositorio;
    }

    @Transactional(readOnly = true)
    public EstadoTributarioDto estado(Long opticaId) {
        DatosTributarios datos = datosRepositorio.findById(opticaId).orElse(null);
        CertificadoEmisor certificado = certificadoRepositorio.findById(opticaId).orElse(null);
        EstadoTributarioDto.Folios resumenFolios = resumenFolios(
                opticaId, DocumentoTributario.BOLETA_ELECTRONICA);
        EstadoTributarioDto.Folios resumenNotas = resumenFolios(
                opticaId, DocumentoTributario.NOTA_CREDITO);

        String motivo = motivoBloqueo(opticaId, datos, certificado, resumenFolios);
        return new EstadoTributarioDto(
                datos != null && certificado != null,
                motivo == null,
                motivo,
                EstadoTributarioDto.Datos.de(datos),
                EstadoTributarioDto.Certificado.de(certificado),
                resumenFolios,
                resumenNotas,
                servicioSuscripciones.tienePlanPagado(opticaId));
    }

    /** Rango de folios activos de un tipo de documento. */
    private EstadoTributarioDto.Folios resumenFolios(Long opticaId, Integer tipoDte) {
        List<FolioCaf> folios = folioRepositorio
                .findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(opticaId, tipoDte);
        if (folios.isEmpty()) {
            return EstadoTributarioDto.Folios.vacio();
        }
        return new EstadoTributarioDto.Folios(
                folios.stream().mapToLong(FolioCaf::disponibles).sum(),
                folios.get(0).getFolioDesde(),
                folios.get(folios.size() - 1).getFolioHasta(),
                folios.get(0).getFolioActual(),
                ServicioFolios.UMBRAL_AVISO);
    }

    /**
     * Devuelve el motivo por el que no se puede emitir, o nulo si esta todo
     * listo. El orden importa: primero lo que el usuario debe configurar.
     */
    private String motivoBloqueo(Long opticaId, DatosTributarios datos,
                                 CertificadoEmisor certificado,
                                 EstadoTributarioDto.Folios folios) {
        if (!simpleApi.configurado()) {
            return "La emision de boletas no esta habilitada en la plataforma";
        }
        // La facturacion electronica tiene costo por uso (folios del SII y
        // cuota de SimpleAPI), asi que no se habilita durante la prueba
        // gratuita de 14 dias: solo con un plan pagado vigente.
        if (!servicioSuscripciones.tienePlanPagado(opticaId)) {
            return "Las boletas electronicas requieren un plan activo. "
                    + "La prueba gratuita no incluye facturacion electronica";
        }
        if (datos == null) {
            return "Faltan los datos tributarios de la optica";
        }
        // La fila puede existir solo para guardar los interruptores, con los
        // datos del emisor aun sin completar.
        if (datos.getRazonSocial() == null || datos.getRazonSocial().isBlank()
                || datos.getGiroSii() == null || datos.getGiroSii().isBlank()
                || datos.getActeco() == null || datos.getActeco() <= 0
                || datos.getDireccion() == null || datos.getDireccion().isBlank()
                || datos.getComuna() == null || datos.getComuna().isBlank()) {
            return "Complete los datos tributarios de la optica";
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
        // Boleta y comprobante ya no son excluyentes: la boleta respalda la
        // venta pagada completa y el comprobante respalda los abonos parciales.
        // Una venta con abono no puede emitir boleta (el SII exige el total
        // pagado), asi que necesita el comprobante como respaldo.
        if (solicitud.comprobanteHabilitado() != null) {
            datos.setComprobanteHabilitado(solicitud.comprobanteHabilitado());
        }
        datos.setActualizadaEn(LocalDateTime.now());
        datosRepositorio.save(datos);
        return estado(opticaId);
    }

    /**
     * Cambia solo los interruptores de boletas y comprobante.
     *
     * <p>No exige los datos del emisor completos: los interruptores se guardan
     * al instante desde Ajustes y una optica sin configuracion del SII igual
     * necesita poder apagar el comprobante. Si la optica aun no tiene fila de
     * datos tributarios se crea con lo que ya esta en "Mi optica"; los campos
     * del SII quedan vacios hasta que se completen en el formulario.
     */
    @Transactional
    public EstadoTributarioDto actualizarInterruptores(Long opticaId,
                                                       Boolean boletasHabilitadas,
                                                       Boolean comprobanteHabilitado) {
        DatosTributarios datos = datosRepositorio.findById(opticaId).orElse(null);
        if (datos == null) {
            Optica optica = opticaRepositorio.findById(opticaId)
                    .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
            datos = new DatosTributarios();
            datos.setOpticaId(opticaId);
            String razon = optica.getRazonSocial();
            datos.setRazonSocial(razon != null && !razon.isBlank() ? razon : optica.getNombre());
            datos.setGiroSii(optica.getGiro() != null ? optica.getGiro() : "");
            datos.setActeco(0);
            datos.setCodigoSucursal(1);
            datos.setDireccion(optica.getDireccion());
            datos.setComuna(optica.getComuna());
        }
        // Activar boletas electronicas exige un plan pagado vigente: la prueba
        // gratuita no incluye facturacion electronica porque consume folios del
        // SII y cuota de SimpleAPI. El comprobante no fiscal no depende del plan.
        if (Boolean.TRUE.equals(boletasHabilitadas)
                && !servicioSuscripciones.tienePlanPagado(opticaId)) {
            throw ApiException.solicitudInvalida(
                    "Las boletas electronicas requieren un plan activo. "
                            + "La prueba gratuita no incluye facturacion electronica");
        }
        if (boletasHabilitadas != null) {
            datos.setBoletasHabilitadas(boletasHabilitadas);
        }
        if (comprobanteHabilitado != null) {
            datos.setComprobanteHabilitado(comprobanteHabilitado);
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

    /** Datos tributarios configurados, o nulo si la optica aun no los cargo. */
    @Transactional(readOnly = true)
    public DatosTributarios datosDe(Long opticaId) {
        return datosRepositorio.findById(opticaId).orElse(null);
    }

    @Transactional(readOnly = true)
    public void exigirPuedeEmitir(Long opticaId) {
        EstadoTributarioDto estado = estado(opticaId);
        if (!estado.puedeEmitir()) {
            throw ApiException.solicitudInvalida(estado.motivo());
        }
    }
}
