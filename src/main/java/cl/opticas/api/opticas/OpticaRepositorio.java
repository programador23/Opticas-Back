package cl.opticas.api.opticas;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OpticaRepositorio extends JpaRepository<Optica, Long> {

    List<Optica> findAllByOrderByNombreAsc();

    boolean existsByRutEmpresa(String rutEmpresa);

    Optional<Optica> findByRutEmpresa(String rutEmpresa);
}
