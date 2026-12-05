package cl.opticas.api.suscripciones;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlanHistorialRepositorio extends JpaRepository<PlanHistorial, Long> {

    List<PlanHistorial> findByPlanIdOrderByCreadaEnDesc(Long planId);
}
