package cl.opticas.api.suscripciones;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.suscripciones.dto.PlanDto;
import cl.opticas.api.suscripciones.dto.PlanHistorialDto;
import cl.opticas.api.suscripciones.dto.SolicitudPlan;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Administracion del catalogo de planes. Solo la usa el master. */
@Service
public class ServicioPlanes {

    private final PlanRepositorio planRepositorio;
    private final PlanHistorialRepositorio planHistorialRepositorio;
    private final SuscripcionRepositorio suscripcionRepositorio;

    public ServicioPlanes(PlanRepositorio planRepositorio,
                          PlanHistorialRepositorio planHistorialRepositorio,
                          SuscripcionRepositorio suscripcionRepositorio) {
        this.planRepositorio = planRepositorio;
        this.planHistorialRepositorio = planHistorialRepositorio;
        this.suscripcionRepositorio = suscripcionRepositorio;
    }

    /** Catalogo completo, incluidos los planes inactivos. */
    @Transactional(readOnly = true)
    public List<PlanDto> listar() {
        return planRepositorio.findAllByOrderByOrdenAsc().stream()
                .map(PlanDto::de)
                .toList();
    }

    @Transactional
    public PlanDto crear(SolicitudPlan solicitud, Long usuarioId) {
        String codigo = solicitud.codigo().trim().toUpperCase();
        if (planRepositorio.existsByCodigo(codigo)) {
            throw ApiException.conflicto("Ya existe un plan con el codigo " + codigo);
        }
        validarPrecios(solicitud);

        Plan plan = new Plan();
        plan.setCodigo(codigo);
        aplicar(plan, solicitud);
        Plan guardado = planRepositorio.save(plan);
        return PlanDto.de(guardado);
    }

    @Transactional
    public PlanDto actualizar(Long id, SolicitudPlan solicitud, Long usuarioId) {
        Plan plan = planRepositorio.findById(id)
                .orElseThrow(() -> ApiException.noEncontrado("Plan no encontrado"));
        String codigo = solicitud.codigo().trim().toUpperCase();
        if (!codigo.equals(plan.getCodigo()) && planRepositorio.existsByCodigo(codigo)) {
            throw ApiException.conflicto("Ya existe un plan con el codigo " + codigo);
        }
        validarPrecios(solicitud);

        List<PlanHistorial> cambios = new ArrayList<>();
        registrar(cambios, plan.getId(), "codigo", plan.getCodigo(), codigo, usuarioId);
        registrar(cambios, plan.getId(), "nombre", plan.getNombre(), solicitud.nombre().trim(),
                usuarioId);
        registrar(cambios, plan.getId(), "descripcion", plan.getDescripcion(),
                limpiar(solicitud.descripcion()), usuarioId);
        registrar(cambios, plan.getId(), "precioMensualClp", plan.getPrecioMensualClp(),
                solicitud.precioMensualClp(), usuarioId);
        registrar(cambios, plan.getId(), "precioAnualClp", plan.getPrecioAnualClp(),
                solicitud.precioAnualClp(), usuarioId);
        registrar(cambios, plan.getId(), "permanente", plan.isPermanente(),
                solicitud.permanente(), usuarioId);
        registrar(cambios, plan.getId(), "precioPermanenteClp", plan.getPrecioPermanenteClp(),
                solicitud.precioPermanenteClp(), usuarioId);
        registrar(cambios, plan.getId(), "maxUsuarios", plan.getMaxUsuarios(),
                solicitud.maxUsuarios(), usuarioId);
        registrar(cambios, plan.getId(), "maxSucursales", plan.getMaxSucursales(),
                solicitud.maxSucursales(), usuarioId);
        registrar(cambios, plan.getId(), "precioSucursalExtraClp",
                plan.getPrecioSucursalExtraClp(),
                solicitud.permanente() ? null : solicitud.precioSucursalExtraClp(), usuarioId);
        registrar(cambios, plan.getId(), "destacado", plan.isDestacado(), solicitud.destacado(),
                usuarioId);
        registrar(cambios, plan.getId(), "orden", plan.getOrden(), solicitud.orden(), usuarioId);
        registrar(cambios, plan.getId(), "activo", plan.isActivo(), solicitud.activo(), usuarioId);
        registrar(cambios, plan.getId(), "ofertaMensualClp", plan.getOfertaMensualClp(),
                solicitud.ofertaMensualClp(), usuarioId);
        registrar(cambios, plan.getId(), "ofertaAnualClp", plan.getOfertaAnualClp(),
                solicitud.ofertaAnualClp(), usuarioId);
        registrar(cambios, plan.getId(), "ofertaHasta", plan.getOfertaHasta(),
                solicitud.ofertaHasta(), usuarioId);

        plan.setCodigo(codigo);
        aplicar(plan, solicitud);
        plan.setActualizadaEn(LocalDateTime.now());
        Plan guardado = planRepositorio.save(plan);
        planHistorialRepositorio.saveAll(cambios);
        return PlanDto.de(guardado);
    }

    /**
     * Desactiva un plan. No se borra: las suscripciones historicas lo
     * referencian y perderian su plan. Se rechaza si tiene suscripciones
     * vigentes, para no dejar opticas operando sobre un plan apagado.
     */
    @Transactional
    public PlanDto desactivar(Long id, Long usuarioId) {
        Plan plan = planRepositorio.findById(id)
                .orElseThrow(() -> ApiException.noEncontrado("Plan no encontrado"));
        boolean enUso = suscripcionRepositorio
                .findByEstadoIn(List.of(EstadoSuscripcion.PRUEBA, EstadoSuscripcion.ACTIVA))
                .stream()
                .anyMatch(suscripcion -> plan.getId().equals(suscripcion.getPlanId()));
        if (enUso) {
            throw ApiException.conflicto(
                    "El plan tiene suscripciones vigentes. Cambielas de plan antes de desactivarlo.");
        }
        if (plan.isActivo()) {
            plan.setActivo(false);
            plan.setActualizadaEn(LocalDateTime.now());
            planRepositorio.save(plan);
            planHistorialRepositorio.save(PlanHistorial.de(plan.getId(), "activo", true, false,
                    usuarioId));
        }
        return PlanDto.de(plan);
    }

    @Transactional(readOnly = true)
    public List<PlanHistorialDto> historial(Long planId) {
        if (!planRepositorio.existsById(planId)) {
            throw ApiException.noEncontrado("Plan no encontrado");
        }
        return planHistorialRepositorio.findByPlanIdOrderByCreadaEnDesc(planId).stream()
                .map(PlanHistorialDto::de)
                .toList();
    }

    /** Precio mensual efectivo: la oferta si esta vigente, si no el de lista. */
    public static long precioMensualEfectivo(Plan plan, LocalDate hoy) {
        if (plan.getOfertaMensualClp() != null && ofertaVigente(plan, hoy)) {
            return plan.getOfertaMensualClp();
        }
        return plan.getPrecioMensualClp();
    }

    /** Precio anual efectivo: la oferta si esta vigente, si no el de lista. */
    public static long precioAnualEfectivo(Plan plan, LocalDate hoy) {
        if (plan.getOfertaAnualClp() != null && ofertaVigente(plan, hoy)) {
            return plan.getOfertaAnualClp();
        }
        return plan.getPrecioAnualClp();
    }

    /** Precio de lista del plan permanente. */
    public static long precioPermanente(Plan plan) {
        return plan.getPrecioPermanenteClp() == null ? 0 : plan.getPrecioPermanenteClp();
    }

    private static boolean ofertaVigente(Plan plan, LocalDate hoy) {
        return plan.getOfertaHasta() == null || !hoy.isAfter(plan.getOfertaHasta());
    }

    private void aplicar(Plan plan, SolicitudPlan solicitud) {
        plan.setNombre(solicitud.nombre().trim());
        plan.setDescripcion(limpiar(solicitud.descripcion()));
        plan.setPrecioMensualClp(solicitud.precioMensualClp());
        plan.setPrecioAnualClp(solicitud.precioAnualClp());
        plan.setPermanente(solicitud.permanente());
        plan.setPrecioPermanenteClp(solicitud.permanente() ? solicitud.precioPermanenteClp() : null);
        plan.setMaxUsuarios(solicitud.maxUsuarios());
        plan.setMaxSucursales(solicitud.maxSucursales());
        plan.setPrecioSucursalExtraClp(
                solicitud.permanente() ? null : solicitud.precioSucursalExtraClp());
        plan.setDestacado(solicitud.destacado());
        plan.setOrden(solicitud.orden());
        plan.setActivo(solicitud.activo());
        plan.setOfertaMensualClp(solicitud.ofertaMensualClp());
        plan.setOfertaAnualClp(solicitud.ofertaAnualClp());
        plan.setOfertaHasta(solicitud.ofertaHasta());
    }

    private void validarPrecios(SolicitudPlan solicitud) {
        if (solicitud.maxSucursales() != null && solicitud.maxSucursales() < 1) {
            throw ApiException.solicitudInvalida(
                    "El maximo de sucursales debe ser al menos 1");
        }
        if (!solicitud.permanente() && solicitud.precioSucursalExtraClp() != null) {
            if (solicitud.maxSucursales() == null) {
                throw ApiException.solicitudInvalida(
                        "Indique cuantas sucursales incluye el plan antes de fijar el precio por sucursal extra");
            }
            if (solicitud.precioSucursalExtraClp() <= 0) {
                throw ApiException.solicitudInvalida(
                        "El precio por sucursal extra debe ser mayor a cero");
            }
        }
        if (solicitud.permanente()) {
            if (solicitud.precioPermanenteClp() == null) {
                throw ApiException.solicitudInvalida(
                        "Debe indicar el precio del plan permanente");
            }
            if (solicitud.precioPermanenteClp() <= 0) {
                throw ApiException.solicitudInvalida(
                        "El precio del plan permanente debe ser mayor a cero");
            }
            if (solicitud.ofertaMensualClp() != null || solicitud.ofertaAnualClp() != null) {
                throw ApiException.solicitudInvalida(
                        "Un plan permanente no admite ofertas mensuales ni anuales");
            }
            return;
        }
        if (solicitud.ofertaMensualClp() != null
                && solicitud.ofertaMensualClp() > solicitud.precioMensualClp()) {
            throw ApiException.solicitudInvalida(
                    "La oferta mensual no puede superar el precio mensual de lista");
        }
        if (solicitud.ofertaAnualClp() != null
                && solicitud.ofertaAnualClp() > solicitud.precioAnualClp()) {
            throw ApiException.solicitudInvalida(
                    "La oferta anual no puede superar el precio anual de lista");
        }
    }

    private void registrar(List<PlanHistorial> cambios, Long planId, String campo,
                           Object anterior, Object nuevo, Long usuarioId) {
        if (Objects.equals(anterior, nuevo)) return;
        cambios.add(PlanHistorial.de(planId, campo, anterior, nuevo, usuarioId));
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
