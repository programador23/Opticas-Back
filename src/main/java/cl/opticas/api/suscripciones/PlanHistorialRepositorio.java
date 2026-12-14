package cl.opticas.api.suscripciones;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PlanHistorialRepositorio extends JpaRepository<PlanHistorial, Long> {

    List<PlanHistorial> findByPlanIdOrderByCreadaEnDesc(Long planId);

    /**
     * Desvincula al usuario del historial de planes antes de borrarlo.
     *
     * <p>{@code plan_historial.usuario_id} referencia {@code usuarios} sin
     * cascada, y el historial de planes es global (no cuelga de la optica):
     * sin esto, eliminar una optica falla si alguno de sus usuarios cambio un
     * plan. El registro se conserva; solo se pierde quien lo hizo.
     */
    @Modifying
    @Query(value = """
            UPDATE plan_historial SET usuario_id = NULL
            WHERE usuario_id IN (SELECT id FROM usuarios WHERE optica_id = :opticaId)
            """, nativeQuery = true)
    void desvincularUsuariosDeOptica(@Param("opticaId") Long opticaId);
}
