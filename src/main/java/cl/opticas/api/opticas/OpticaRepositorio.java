package cl.opticas.api.opticas;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface OpticaRepositorio extends JpaRepository<Optica, Long> {

    List<Optica> findAllByOrderByNombreAsc();

    boolean existsByRutEmpresa(String rutEmpresa);

    Optional<Optica> findByRutEmpresa(String rutEmpresa);

    Optional<Optica> findBySlugAndActivaTrue(String slug);

    @Query(value = "SELECT optica_generar_slug(:nombre)", nativeQuery = true)
    String generarSlug(@Param("nombre") String nombre);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Optica o where o.id = :id")
    Optional<Optica> bloquear(@Param("id") Long id);
}
