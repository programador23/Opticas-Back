package cl.opticas.api.suscripciones;

import cl.opticas.api.comun.ApiException;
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

    public ServicioSuscripciones(PlanRepositorio planRepositorio,
                                 SuscripcionRepositorio suscripcionRepositorio) {
        this.planRepositorio = planRepositorio;
        this.suscripcionRepositorio = suscripcionRepositorio;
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
        return suscripcionRepositorio.save(suscripcion);
    }

    /** Activa o renueva el cobro de una optica. Solo lo usa el master. */
    @Transactional
    public SuscripcionDto activar(Long opticaId, String codigoPlan, Ciclo ciclo) {
        Plan plan = planRepositorio.findByCodigo(codigoPlan)
                .orElseThrow(() -> ApiException.solicitudInvalida("El plan indicado no existe"));
        LocalDate hoy = LocalDate.now();

        // Cierra la suscripcion vigente anterior, si existe. Se marca VENCIDA
        // cuando ya expiro y CANCELADA cuando se reemplaza antes de tiempo.
        // El flush es necesario para que el indice unico parcial libere la
        // optica antes de insertar la nueva suscripcion.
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

        long monto = ciclo == Ciclo.ANUAL ? plan.getPrecioAnualClp() : plan.getPrecioMensualClp();
        Suscripcion nueva = new Suscripcion();
        nueva.setOpticaId(opticaId);
        nueva.setPlanId(plan.getId());
        nueva.setCiclo(ciclo);
        nueva.setEstado(EstadoSuscripcion.ACTIVA);
        nueva.setInicio(hoy);
        nueva.setFin(ciclo == Ciclo.ANUAL ? hoy.plusYears(1) : hoy.plusMonths(1));
        nueva.setMontoClp(monto);
        Suscripcion guardada = suscripcionRepositorio.save(nueva);
        return SuscripcionDto.de(guardada, plan.getCodigo(), plan.getNombre(), hoy);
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
}
