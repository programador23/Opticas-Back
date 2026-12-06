package cl.opticas.api.suscripciones;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SuscripcionRepositorio extends JpaRepository<Suscripcion, Long> {

    /** Suscripcion vigente (en prueba o activa) de una optica. */
    Optional<Suscripcion> findByOpticaIdAndEstadoIn(Long opticaId, List<EstadoSuscripcion> estados);

    List<Suscripcion> findByOpticaIdOrderByCreadaEnDesc(Long opticaId);

    /** Suscripciones vigentes de todas las opticas, para listar sin N+1. */
    List<Suscripcion> findByEstadoIn(List<EstadoSuscripcion> estados);

    List<Suscripcion> findAllByOrderByCreadaEnDesc();

    List<Suscripcion> findByEstadoOrderByCreadaEnDesc(EstadoSuscripcion estado);
    @Modifying
    @Query("DELETE FROM Suscripcion s WHERE s.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}