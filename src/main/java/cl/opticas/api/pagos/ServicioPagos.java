package cl.opticas.api.pagos;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.pagos.dto.PagoDto;
import cl.opticas.api.suscripciones.Ciclo;
import cl.opticas.api.suscripciones.Plan;
import cl.opticas.api.suscripciones.PlanRepositorio;
import cl.opticas.api.suscripciones.Promocion;
import cl.opticas.api.suscripciones.ServicioPlanes;
import cl.opticas.api.suscripciones.ServicioPromociones;
import cl.opticas.api.suscripciones.ServicioSuscripciones;
import cl.opticas.api.suscripciones.Suscripcion;
import cl.opticas.api.suscripciones.SuscripcionRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Cobro de suscripciones con Mercado Pago (Checkout Pro).
 *
 * <p>Flujo: el admin de la optica pide un checkout, se crea un pago PENDIENTE
 * con el monto ya calculado (precio del plan con la mejor promocion vigente) y
 * se le devuelve la URL de Mercado Pago. Cuando el pago se aprueba —por webhook
 * o por confirmacion simulada— se activa la suscripcion.
 *
 * <p>Sin access token configurado el servicio opera en modo simulado: la URL
 * de checkout apunta al frontend y la confirmacion es un endpoint explicito.
 */
@Service
public class ServicioPagos {

    private static final Logger registro = LoggerFactory.getLogger(ServicioPagos.class);

    private final PagoSuscripcionRepositorio pagoRepositorio;
    private final PlanRepositorio planRepositorio;
    private final SuscripcionRepositorio suscripcionRepositorio;
    private final ServicioPromociones servicioPromociones;
    private final ServicioSuscripciones servicioSuscripciones;
    private final ConfiguracionMercadoPago configuracion;
    private final ClienteMercadoPago cliente;

    public ServicioPagos(PagoSuscripcionRepositorio pagoRepositorio,
                         PlanRepositorio planRepositorio,
                         SuscripcionRepositorio suscripcionRepositorio,
                         ServicioPromociones servicioPromociones,
                         ServicioSuscripciones servicioSuscripciones,
                         ConfiguracionMercadoPago configuracion,
                         ClienteMercadoPago cliente) {
        this.pagoRepositorio = pagoRepositorio;
        this.planRepositorio = planRepositorio;
        this.suscripcionRepositorio = suscripcionRepositorio;
        this.servicioPromociones = servicioPromociones;
        this.servicioSuscripciones = servicioSuscripciones;
        this.configuracion = configuracion;
        this.cliente = cliente;
    }

    /**
     * Crea el checkout de un plan para una optica. Si ya habia un pago
     * pendiente se marca EXPIRADO para liberar el indice unico y no dejar dos
     * checkouts abiertos sobre la misma optica.
     */
    @Transactional
    public PagoDto crearCheckout(Long opticaId, String planCodigo, Ciclo ciclo,
                                 Long usuarioId, String emailPagador) {
        Plan plan = planRepositorio.findByCodigo(planCodigo.trim().toUpperCase())
                .orElseThrow(() -> ApiException.solicitudInvalida("El plan indicado no existe"));
        if (!plan.isActivo()) {
            throw ApiException.solicitudInvalida("El plan indicado no esta disponible");
        }

        Ciclo efectivo = ServicioSuscripciones.cicloDe(plan, ciclo);
        LocalDate hoy = LocalDate.now();
        long precioLista = switch (efectivo) {
            case ANUAL -> ServicioPlanes.precioAnualEfectivo(plan, hoy);
            case PERMANENTE -> ServicioPlanes.precioPermanente(plan);
            case MENSUAL -> ServicioPlanes.precioMensualEfectivo(plan, hoy);
        };
        Promocion promocion = servicioPromociones.mejorPara(plan.getId(), precioLista, hoy);
        long descuento = promocion == null ? 0 : promocion.descuento(precioLista);
        long monto = precioLista - descuento;
        if (monto <= 0) {
            throw ApiException.solicitudInvalida(
                    "El monto a pagar debe ser mayor a cero. Revise las ofertas del plan.");
        }

        pagoRepositorio.findByOpticaIdAndEstado(opticaId, EstadoPago.PENDIENTE)
                .ifPresent(anterior -> {
                    anterior.setEstado(EstadoPago.EXPIRADO);
                    anterior.setActualizadoEn(LocalDateTime.now());
                    pagoRepositorio.saveAndFlush(anterior);
                });

        PagoSuscripcion pago = new PagoSuscripcion();
        pago.setOpticaId(opticaId);
        pago.setPlanId(plan.getId());
        pago.setCiclo(efectivo);
        pago.setMontoClp(monto);
        pago.setDescuentoClp(descuento);
        pago.setPromocionId(promocion == null ? null : promocion.getId());
        pago.setEstado(EstadoPago.PENDIENTE);
        pago.setCreadoPor(usuarioId);
        PagoSuscripcion guardado = pagoRepositorio.saveAndFlush(pago);

        String titulo = "Enfoca " + plan.getNombre() + " ("
                + switch (efectivo) {
                    case ANUAL -> "anual";
                    case PERMANENTE -> "permanente";
                    case MENSUAL -> "mensual";
                } + ")";

        if (configuracion.configurado()) {
            // El retorno vuelve al frontend; la notificacion va al backend.
            // Son origenes distintos: en desarrollo el backend vive detras de
            // un tunel y el frontend en localhost.
            String urlRetorno = configuracion.urlFrontend() + "/pago?pago=" + guardado.getId();
            String urlNotificacion = configuracion.urlBackend().isEmpty()
                    ? null
                    : configuracion.urlBackend() + "/api/publico/pagos/webhook";
            ClienteMercadoPago.Preferencia preferencia = cliente.crearPreferencia(
                    titulo, monto, emailPagador, String.valueOf(guardado.getId()),
                    urlRetorno, urlNotificacion);
            guardado.setPreferenciaId(preferencia.id());
            guardado.setUrlCheckout(preferencia.urlCheckout());
        } else {
            // Modo simulado: el checkout se resuelve en el frontend.
            guardado.setPreferenciaId("SIM-" + guardado.getId());
            guardado.setUrlCheckout(configuracion.urlFrontend()
                    + "/pago?pago=" + guardado.getId());
        }

        guardado.setActualizadoEn(LocalDateTime.now());
        PagoSuscripcion finalizado = pagoRepositorio.save(guardado);
        return PagoDto.de(finalizado, plan.getCodigo(), plan.getNombre());
    }

    /**
     * Confirma un pago simulado. Solo se permite cuando no hay access token
     * configurado: con credenciales reales la unica via valida es el webhook.
     */
    @Transactional
    public PagoDto confirmarSimulado(Long pagoId, Long opticaId) {
        if (configuracion.configurado()) {
            throw ApiException.prohibido(
                    "La confirmacion manual no esta disponible con Mercado Pago configurado");
        }
        PagoSuscripcion pago = pagoRepositorio.findById(pagoId)
                .orElseThrow(() -> ApiException.noEncontrado("Pago no encontrado"));
        if (!pago.getOpticaId().equals(opticaId)) {
            throw ApiException.prohibido("El pago no pertenece a la optica activa");
        }
        return aprobar(pago, "SIM-" + pago.getId());
    }

    /**
     * Procesa la notificacion de Mercado Pago. Valida la firma, consulta el
     * pago real y, si esta aprobado, activa la suscripcion.
     *
     * <p>Mercado Pago reintenta ante cualquier respuesta que no sea 2xx. Por
     * eso, una vez validada la firma, los problemas al consultar el pago se
     * registran y se responde OK: el estado se reconcilia igual cuando el
     * cliente vuelve al frontend. Solo la firma invalida corta con 403.
     */
    @Transactional
    public void procesarWebhook(String firma, String requestId, String tipo,
                                String dataId, String pagoIdExterno) {
        if (!configuracion.configurado()) {
            registro.warn("Webhook de Mercado Pago recibido sin access token configurado");
            return;
        }
        if (!cliente.firmaValida(firma, requestId, dataId)) {
            throw ApiException.prohibido("Firma del webhook invalida");
        }
        if (pagoIdExterno == null || pagoIdExterno.isBlank()) {
            registro.info("Webhook de Mercado Pago sin id de pago (tipo {})", tipo);
            return;
        }

        ClienteMercadoPago.PagoExterno externo;
        try {
            externo = cliente.consultarPago(pagoIdExterno);
        } catch (Exception ex) {
            registro.warn("No fue posible consultar el pago {} notificado por webhook: {}",
                    pagoIdExterno, ex.getMessage());
            return;
        }

        Long referencia = parsearId(externo.referenciaExterna());
        PagoSuscripcion pago = pagoRepositorio.findByPagoExternoId(externo.id())
                .or(() -> referencia == null
                        ? java.util.Optional.empty()
                        : pagoRepositorio.findById(referencia))
                .orElse(null);
        if (pago == null) {
            registro.warn("Webhook de Mercado Pago para un pago desconocido: {}", externo.id());
            return;
        }
        if (!pago.pendiente()) {
            // Reintento del proveedor sobre un pago ya resuelto: no se repite.
            return;
        }

        switch (externo.estado()) {
            case "approved" -> {
                if (!montoCoincide(pago, externo)) {
                    registro.error("Pago {} aprobado por {} CLP pero se esperaban {} CLP. "
                                    + "No se activa la suscripcion.",
                            externo.id(), externo.montoClp(), pago.getMontoClp());
                    return;
                }
                aprobar(pago, externo.id());
            }
            case "rejected" -> resolver(pago, EstadoPago.RECHAZADO, externo.id());
            case "cancelled" -> resolver(pago, EstadoPago.CANCELADO, externo.id());
            case "refunded", "charged_back" -> resolver(pago, EstadoPago.CANCELADO, externo.id());
            default -> registro.info("Pago {} en estado {} sin accion", externo.id(), externo.estado());
        }
    }

    /**
     * El monto aprobado por Mercado Pago debe coincidir con el que se cobro al
     * crear el checkout. Si no coincide, no se activa nada: evita que una
     * preferencia manipulada active un plan superior por menos dinero.
     */
    private static boolean montoCoincide(PagoSuscripcion pago,
                                         ClienteMercadoPago.PagoExterno externo) {
        return externo.montoClp() == pago.getMontoClp();
    }

    /**
     * Estado de un pago. Si sigue PENDIENTE y hay credenciales, se consulta
     * Mercado Pago para sincronizarlo: el webhook puede no llegar (tunel
     * caido, red, reintento perdido) y el cliente igual necesita ver el
     * resultado al volver del checkout.
     */
    @Transactional
    public PagoDto estado(Long pagoId, Long opticaId) {
        PagoSuscripcion pago = pagoRepositorio.findById(pagoId)
                .orElseThrow(() -> ApiException.noEncontrado("Pago no encontrado"));
        if (!pago.getOpticaId().equals(opticaId)) {
            throw ApiException.prohibido("El pago no pertenece a la optica activa");
        }
        if (pago.pendiente() && configuracion.configurado()) {
            sincronizar(pago);
        }
        return aDto(pago);
    }

    /**
     * Consulta el pago en Mercado Pago y aplica el resultado. Se usa tanto
     * desde el webhook como al consultar el estado. Nunca propaga el error
     * del proveedor: si falla, el pago queda PENDIENTE y se reintenta luego.
     */
    private void sincronizar(PagoSuscripcion pago) {
        try {
            ClienteMercadoPago.PagoExterno externo =
                    cliente.consultarPorReferencia(String.valueOf(pago.getId()));
            if (externo == null) {
                return;
            }
            switch (externo.estado()) {
                case "approved" -> {
                    if (!montoCoincide(pago, externo)) {
                        registro.error("Pago {} aprobado por {} CLP pero se esperaban {} CLP. "
                                        + "No se activa la suscripcion.",
                                externo.id(), externo.montoClp(), pago.getMontoClp());
                        return;
                    }
                    aprobar(pago, externo.id());
                }
                case "rejected" -> resolver(pago, EstadoPago.RECHAZADO, externo.id());
                case "cancelled" -> resolver(pago, EstadoPago.CANCELADO, externo.id());
                case "refunded", "charged_back" ->
                        resolver(pago, EstadoPago.CANCELADO, externo.id());
                default -> registro.info("Pago {} sigue en estado {}",
                        externo.id(), externo.estado());
            }
        } catch (Exception ex) {
            registro.warn("No fue posible sincronizar el pago {} con Mercado Pago: {}",
                    pago.getId(), ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<PagoDto> listarPorOptica(Long opticaId) {
        Map<Long, Plan> planes = planRepositorio.findAll().stream()
                .collect(Collectors.toMap(Plan::getId, plan -> plan));
        return pagoRepositorio.findByOpticaIdOrderByCreadoEnDesc(opticaId).stream()
                .filter(pago -> planes.containsKey(pago.getPlanId()))
                .map(pago -> {
                    Plan plan = planes.get(pago.getPlanId());
                    return PagoDto.de(pago, plan.getCodigo(), plan.getNombre());
                })
                .toList();
    }

    /** Historial completo de cobros. Solo lo usa el master. */
    @Transactional(readOnly = true)
    public List<PagoDto> listarTodos() {
        Map<Long, Plan> planes = planRepositorio.findAll().stream()
                .collect(Collectors.toMap(Plan::getId, plan -> plan));
        return pagoRepositorio.findAllByOrderByCreadoEnDesc().stream()
                .filter(pago -> planes.containsKey(pago.getPlanId()))
                .map(pago -> {
                    Plan plan = planes.get(pago.getPlanId());
                    return PagoDto.de(pago, plan.getCodigo(), plan.getNombre());
                })
                .toList();
    }

    /** Marca el pago como aprobado y activa la suscripcion de la optica. */
    private PagoDto aprobar(PagoSuscripcion pago, String pagoExternoId) {
        Suscripcion suscripcion = servicioSuscripciones.activarPagada(
                pago.getOpticaId(), pago.getPlanId(), pago.getCiclo(),
                pago.getMontoClp(), pago.getDescuentoClp(), pago.getPromocionId());

        pago.setEstado(EstadoPago.APROBADO);
        pago.setPagoExternoId(pagoExternoId);
        pago.setSuscripcionId(suscripcion.getId());
        pago.setPagadoEn(LocalDateTime.now());
        pago.setActualizadoEn(LocalDateTime.now());
        return aDto(pagoRepositorio.save(pago));
    }

    private void resolver(PagoSuscripcion pago, EstadoPago estado, String pagoExternoId) {
        pago.setEstado(estado);
        pago.setPagoExternoId(pagoExternoId);
        pago.setActualizadoEn(LocalDateTime.now());
        pagoRepositorio.save(pago);
    }

    private PagoDto aDto(PagoSuscripcion pago) {
        Plan plan = planRepositorio.findById(pago.getPlanId())
                .orElseThrow(() -> ApiException.noEncontrado("Plan no encontrado"));
        return PagoDto.de(pago, plan.getCodigo(), plan.getNombre(), finDeSuscripcion(pago));
    }

    /**
     * Fin de la suscripcion creada por este pago. Se resuelve en una consulta
     * aparte para que el comprobante muestre hasta cuando queda vigente.
     */
    private LocalDate finDeSuscripcion(PagoSuscripcion pago) {
        if (pago.getSuscripcionId() == null) {
            return null;
        }
        return suscripcionRepositorio.findById(pago.getSuscripcionId())
                .map(Suscripcion::getFin)
                .orElse(null);
    }

    private Long parsearId(String valor) {
        if (valor == null || valor.isBlank()) return null;
        try {
            return Long.valueOf(valor.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
