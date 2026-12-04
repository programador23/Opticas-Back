package cl.opticas.api.suscripciones;

import org.springframework.data.jpa.repository.JpaRepository;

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
}
