package cl.opticas.api.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProfesionalRepositorio extends JpaRepository<Profesional, Long> {
    List<Profesional> findByOpticaIdOrderByNombreAsc(Long opticaId);
    Optional<Profesional> findByIdAndOpticaId(Long id, Long opticaId);
}
