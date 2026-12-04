package cl.opticas.api.suscripciones;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlanRepositorio extends JpaRepository<Plan, Long> {

    List<Plan> findByActivoTrueOrderByOrdenAsc();

    Optional<Plan> findByCodigo(String codigo);
}
