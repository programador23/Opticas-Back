package cl.opticas.api.suscripciones;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.suscripciones.dto.PlanDto;
import cl.opticas.api.suscripciones.dto.SuscripcionDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ServicioSuscripciones {

    /** Dias de prueba gratuita al crear una optica nueva. */
    static final int DIAS_PRUEBA = 14;

    private final PlanRepositorio planRepositorio;
    private final SuscripcionRepositorio suscripcionRepositorio;
    private final ServicioPromociones servicioPromociones;
    private final OpticaRepositorio opticaRepositorio;

    public ServicioSuscripciones(PlanRepositorio planRepositorio,
                                 SuscripcionRepositorio suscripcionRepositorio,
                                 ServicioPromociones servicioPromociones,
                                 OpticaRepositorio opticaRepositorio) {
        this.planRepositorio = planRepositorio;
        this.suscripcionRepositorio = suscripcionRepositorio;
        this.servicioPromociones = servicioPromociones;
        this.opticaRepositorio = opticaRepositorio;
    }

    @Transactional(readOnly = true)
    public List<PlanDto> planes() {
        return planRepositorio.findByActivoTrueOrderByOrdenAsc().stream()
                .map(PlanDto::de)
                .toList();
    }

    /**
     * Crea la suscripcion en periodo de prueba para una optica recien creada.
     * Se llama dentro de la misma transaccion que crea la optica.
     */
    @Transactional
    public Suscripcion iniciarPrueba(Long opticaId, String codigoPlan) {
        Plan plan = planRepositorio.findByCodigo(codigoPlan)
                .orElseThrow(() -> ApiException.solicitudInvalida("El plan indicado no existe"));
        LocalDate hoy = LocalDate.now();

        Suscripcion suscripcion = new Suscripcion();
        suscripcion.setOpticaId(opticaId);
        suscripcion.setPlanId(plan.getId());
        suscripcion.setCiclo(Ciclo.MENSUAL);
        suscripcion.setEstado(EstadoSuscripcion.PRUEBA);
        suscripcion.setInicio(hoy);
        suscripcion.setFin(hoy.plusDays(DIAS_PRUEBA));
        suscripcion.setMontoClp(0);
        Suscripcion guardada = suscripcionRepositorio.save(suscripcion);
        aplicarCupo(opticaId, plan);
        return guardada;
    }

    /** Activa o renueva el cobro de una optica. Solo lo usa el master. */
    @Transactional
    public SuscripcionDto activar(Long opticaId, String codigoPlan, Ciclo ciclo) {
        Plan plan = planRepositorio.findByCodigo(codigoPlan)
                .orElseThrow(() -> ApiException.solicitudInvalida("El plan indicado no existe"));
        LocalDate hoy = LocalDate.now();

        long montoLista = ciclo == Ciclo.ANUAL ? plan.getPrecioAnualClp() : plan.getPrecioMensualClp();
        Promocion promocion = servicioPromociones.mejorPara(plan.getId(), montoLista, hoy);
        long descuento = promocion == null ? 0 : promocion.descuento(montoLista);

        Suscripcion guardada = reemplazarVigente(opticaId, plan, ciclo, hoy,
                montoLista - descuento, descuento,
                promocion == null ? null : promocion.getId());
        return SuscripcionDto.de(guardada, plan.getCodigo(), plan.getNombre(), hoy);
    }

    /**
     * Activa la suscripcion de un pago ya aprobado. El monto y el descuento
     * vienen del pago: se congelaron al abrir el checkout, asi que un cambio
     * de precio o de promocion posterior no altera lo que el cliente pago.
     */
    @Transactional
    public Suscripcion activarPagada(Long opticaId, Long planId, Ciclo ciclo,
                                     long montoClp, long descuentoClp, Long promocionId) {
        Plan plan = planRepositorio.findById(planId)
                .orElseThrow(() -> ApiException.noEncontrado("Plan no encontrado"));
        LocalDate hoy = LocalDate.now();
        Suscripcion guardada = reemplazarVigente(opticaId, plan, ciclo, hoy,
                montoClp, descuentoClp, promocionId);
        return guardada;
    }

    /**
     * Cierra la suscripcion vigente anterior e inserta la nueva. Se marca
     * VENCIDA cuando ya expiro y CANCELADA cuando se reemplaza antes de
     * tiempo. El flush es necesario para que el indice unico parcial libere
     * la optica antes de insertar la nueva suscripcion.
     */
    private Suscripcion reemplazarVigente(Long opticaId, Plan plan, Ciclo ciclo, LocalDate hoy,
                                          long montoClp, long descuentoClp, Long promocionId) {
        suscripcionRepositorio
                .findByOpticaIdAndEstadoIn(opticaId,
                        List.of(EstadoSuscripcion.PRUEBA, EstadoSuscripcion.ACTIVA))
                .ifPresent(anterior -> {
                    anterior.setEstado(anterior.getFin().isBefore(hoy)
                            ? EstadoSuscripcion.VENCIDA
                            : EstadoSuscripcion.CANCELADA);
                    anterior.setActualizadaEn(java.time.LocalDateTime.now());
                    suscripcionRepositorio.saveAndFlush(anterior);
                });

        Suscripcion nueva = new Suscripcion();
        nueva.setOpticaId(opticaId);
        nueva.setPlanId(plan.getId());
        nueva.setCiclo(ciclo);
        nueva.setEstado(EstadoSuscripcion.ACTIVA);
        nueva.setInicio(hoy);
        nueva.setFin(ciclo == Ciclo.ANUAL ? hoy.plusYears(1) : hoy.plusMonths(1));
        nueva.setMontoClp(montoClp);
        nueva.setDescuentoClp(descuentoClp);
        nueva.setPromocionId(promocionId);
        Suscripcion guardada = suscripcionRepositorio.save(nueva);
        aplicarCupo(opticaId, plan);
        return guardada;
    }

    /**
     * El tope de usuarios de la optica lo fija el plan contratado. Sin esto,
     * una optica que paga un plan con usuarios ilimitados seguiria limitada
     * al valor por defecto de V20 (3).
     */
    private void aplicarCupo(Long opticaId, Plan plan) {
        opticaRepositorio.findById(opticaId).ifPresent(optica -> {
            optica.setMaxUsuarios(plan.getMaxUsuarios());
            opticaRepositorio.save(optica);
        });
    }

    @Transactional(readOnly = true)
    public SuscripcionDto estado(Long opticaId) {
        LocalDate hoy = LocalDate.now();
        Suscripcion suscripcion = suscripcionRepositorio
                .findByOpticaIdAndEstadoIn(opticaId,
                        List.of(EstadoSuscripcion.PRUEBA, EstadoSuscripcion.ACTIVA))
                .or(() -> suscripcionRepositorio.findByOpticaIdOrderByCreadaEnDesc(opticaId).stream().findFirst())
                .orElseThrow(() -> ApiException.noEncontrado("La optica no tiene suscripcion"));
        Plan plan = planRepositorio.findById(suscripcion.getPlanId())
                .orElseThrow(() -> ApiException.noEncontrado("Plan no encontrado"));
        return SuscripcionDto.de(suscripcion, plan.getCodigo(), plan.getNombre(), hoy);
    }

    /**
     * Suscripciones vigentes de todas las opticas, indexadas por opticaId.
     * Se resuelve en dos consultas para no caer en N+1 al listar opticas.
     */
    @Transactional(readOnly = true)
    public Map<Long, SuscripcionDto> vigentesPorOptica() {
        LocalDate hoy = LocalDate.now();
        Map<Long, Plan> planes = planRepositorio.findAll().stream()
                .collect(Collectors.toMap(Plan::getId, plan -> plan));
        return suscripcionRepositorio
                .findByEstadoIn(List.of(EstadoSuscripcion.PRUEBA, EstadoSuscripcion.ACTIVA))
                .stream()
                .filter(suscripcion -> planes.containsKey(suscripcion.getPlanId()))
                .collect(Collectors.toMap(
                        Suscripcion::getOpticaId,
                        suscripcion -> {
                            Plan plan = planes.get(suscripcion.getPlanId());
                            return SuscripcionDto.de(suscripcion, plan.getCodigo(),
                                    plan.getNombre(), hoy);
                        },
                        (vigente, otra) -> vigente));
    }

    /** Indica si la optica puede operar segun su suscripcion. */
    @Transactional(readOnly = true)
    public boolean puedeOperar(Long opticaId) {
        return suscripcionRepositorio
                .findByOpticaIdAndEstadoIn(opticaId,
                        List.of(EstadoSuscripcion.PRUEBA, EstadoSuscripcion.ACTIVA))
                .map(suscripcion -> suscripcion.vigente(LocalDate.now()))
                .orElse(false);
    }

        /**
         * Indica si la optica tiene un plan <b>pagado</b> vigente.
         *
         * <p>Es mas estricto que {@link #puedeOperar}: la prueba de 14 dias permite
         * usar el sistema, pero no habilita las funciones que tienen costo por uso
         * ante terceros. La facturacion electronica consume folios y cuota de
         * SimpleAPI, y una optica que nunca paga los consumiria gratis durante toda
         * la prueba.
         */
        @Transactional(readOnly = true)
        public boolean tienePlanPagado(Long opticaId) {
            return suscripcionRepositorio
                    .findByOpticaIdAndEstadoIn(opticaId, List.of(EstadoSuscripcion.ACTIVA))
                    .map(suscripcion -> suscripcion.vigente(LocalDate.now()))
                    .orElse(false);
        }

    /** Todas las suscripciones, con filtros opcionales por estado y optica. */
    @Transactional(readOnly = true)
    public List<SuscripcionDto> listarTodas(String estado, Long opticaId) {
        LocalDate hoy = LocalDate.now();
        Map<Long, Plan> planes = planRepositorio.findAll().stream()
                .collect(Collectors.toMap(Plan::getId, plan -> plan));

        List<Suscripcion> suscripciones = estado == null || estado.isBlank()
                ? suscripcionRepositorio.findAllByOrderByCreadaEnDesc()
                : suscripcionRepositorio.findByEstadoOrderByCreadaEnDesc(
                        EstadoSuscripcion.valueOf(estado.trim().toUpperCase()));

        return suscripciones.stream()
                .filter(suscripcion -> opticaId == null || opticaId.equals(suscripcion.getOpticaId()))
                .filter(suscripcion -> planes.containsKey(suscripcion.getPlanId()))
                .map(suscripcion -> {
                    Plan plan = planes.get(suscripcion.getPlanId());
                    return SuscripcionDto.de(suscripcion, plan.getCodigo(), plan.getNombre(), hoy);
                })
                .toList();
    }

    /** Cancela la suscripcion vigente de una optica. Solo lo usa el master. */
    @Transactional
    public SuscripcionDto cancelar(Long opticaId) {
        LocalDate hoy = LocalDate.now();
        Suscripcion suscripcion = suscripcionRepositorio
                .findByOpticaIdAndEstadoIn(opticaId,
                        List.of(EstadoSuscripcion.PRUEBA, EstadoSuscripcion.ACTIVA))
                .orElseThrow(() -> ApiException.noEncontrado(
                        "La optica no tiene una suscripcion vigente que cancelar"));

        suscripcion.setEstado(suscripcion.getFin().isBefore(hoy)
                ? EstadoSuscripcion.VENCIDA
                : EstadoSuscripcion.CANCELADA);
        suscripcion.setActualizadaEn(java.time.LocalDateTime.now());
        Suscripcion guardada = suscripcionRepositorio.saveAndFlush(suscripcion);

        Plan plan = planRepositorio.findById(guardada.getPlanId())
                .orElseThrow(() -> ApiException.noEncontrado("Plan no encontrado"));
        return SuscripcionDto.de(guardada, plan.getCodigo(), plan.getNombre(), hoy);
    }

    /**
     * Extiende la suscripcion vigente de una optica en la cantidad de dias
     * indicada. Se usa para cortesias o compensaciones. Solo lo usa el master.
     */
    @Transactional
    public SuscripcionDto extender(Long opticaId, int dias) {
        if (dias <= 0) {
            throw ApiException.solicitudInvalida("Los dias a extender deben ser mayores a cero");
        }
        LocalDate hoy = LocalDate.now();
        Suscripcion suscripcion = suscripcionRepositorio
                .findByOpticaIdAndEstadoIn(opticaId,
                        List.of(EstadoSuscripcion.PRUEBA, EstadoSuscripcion.ACTIVA))
                .orElseThrow(() -> ApiException.noEncontrado(
                        "La optica no tiene una suscripcion vigente que extender"));

        // Si ya expiro, se extiende desde hoy para no regalar dias pasados.
        LocalDate base = suscripcion.getFin().isBefore(hoy) ? hoy : suscripcion.getFin();
        suscripcion.setFin(base.plusDays(dias));
        suscripcion.setActualizadaEn(java.time.LocalDateTime.now());
        Suscripcion guardada = suscripcionRepositorio.saveAndFlush(suscripcion);

        Plan plan = planRepositorio.findById(guardada.getPlanId())
                .orElseThrow(() -> ApiException.noEncontrado("Plan no encontrado"));
        return SuscripcionDto.de(guardada, plan.getCodigo(), plan.getNombre(), hoy);
    }
}
