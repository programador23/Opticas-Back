package cl.opticas.api.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CitaRepositorio extends JpaRepository<Cita, Long> {

    Optional<Cita> findByIdAndOpticaId(Long id, Long opticaId);

    @Query("""
            SELECT c FROM Cita c
            WHERE c.opticaId = :opticaId AND c.inicio >= :desde AND c.inicio < :hasta
            ORDER BY c.inicio
            """)
    List<Cita> delRango(@Param("opticaId") Long opticaId,
                        @Param("desde") LocalDateTime desde,
                        @Param("hasta") LocalDateTime hasta);

    @Query("""
            SELECT c FROM Cita c
            WHERE c.opticaId = :opticaId AND c.inicio >= :desde AND c.inicio < :hasta
              AND LOWER(c.profesionalNombre) LIKE LOWER(CONCAT('%', :profesional, '%'))
            ORDER BY c.inicio
            """)
    List<Cita> delRangoPorProfesional(@Param("opticaId") Long opticaId,
                                      @Param("desde") LocalDateTime desde,
                                      @Param("hasta") LocalDateTime hasta,
                                      @Param("profesional") String profesional);
}
