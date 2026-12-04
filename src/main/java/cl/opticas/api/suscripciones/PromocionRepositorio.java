package cl.opticas.api.suscripciones;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PromocionRepositorio extends JpaRepository<Promocion, Long> {

    List<Promocion> findAllByOrderByCreadaEnDesc();

    Optional<Promocion> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);

    /**
     * Promociones activas que aplican a un plan en una fecha dada. Incluye las
     * globales (plan_id nulo) y las especificas del plan.
     */
    List<Promocion> findByActivoTrueAndVigenteDesdeLessThanEqualAndVigenteHastaGreaterThanEqual(
            LocalDate desde, LocalDate hasta);
}
