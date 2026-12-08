package cl.opticas.api.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CitaRepositorio extends JpaRepository<Cita, Long> {

    Optional<Cita> findByIdAndOpticaId(Long id, Long opticaId);

    @Query("""
            SELECT c FROM Cita c WHERE c.opticaId = :opticaId
              AND (c.profesionalId = :profesionalId OR
                  (c.profesionalId IS NULL AND LOWER(TRIM(c.profesionalNombre)) = LOWER(TRIM(:nombre))))
              AND c.estado <> cl.opticas.api.comun.EstadoCita.CANCELADA
              AND c.inicio < :hasta AND c.fin > :desde
            """)
    List<Cita> solapadas(@Param("opticaId") Long opticaId, @Param("profesionalId") Long profesionalId,
                         @Param("nombre") String nombre, @Param("desde") LocalDateTime desde,
                         @Param("hasta") LocalDateTime hasta);

    @Modifying
    @Query("""
            UPDATE Cita c SET c.profesionalId = :profesionalId
            WHERE c.opticaId = :opticaId AND c.profesionalId IS NULL
              AND LOWER(TRIM(c.profesionalNombre)) = LOWER(TRIM(:nombre))
            """)
    int asociarHistoricas(@Param("opticaId") Long opticaId, @Param("profesionalId") Long profesionalId,
                          @Param("nombre") String nombre);

    /**
     * Desvincula las citas de un profesional que se va a eliminar. La cita
     * conserva profesional_nombre como texto, asi que la trazabilidad no se
     * pierde: solo deja de apuntar a una fila que ya no existe.
     */
    @Modifying
    @Query("UPDATE Cita c SET c.profesionalId = NULL WHERE c.profesionalId = :profesionalId")
    int desvincularProfesional(@Param("profesionalId") Long profesionalId);

    @Query("""
            SELECT c FROM Cita c
            WHERE c.opticaId = :opticaId AND c.sucursalId = :sucursalId
              AND c.inicio >= :desde AND c.inicio < :hasta
            ORDER BY c.inicio
            """)
    List<Cita> delRango(@Param("opticaId") Long opticaId,
                        @Param("sucursalId") Long sucursalId,
                        @Param("desde") LocalDateTime desde,
                        @Param("hasta") LocalDateTime hasta);

    @Query("""
            SELECT c FROM Cita c
            WHERE c.opticaId = :opticaId AND c.sucursalId = :sucursalId
              AND c.inicio >= :desde AND c.inicio < :hasta
              AND LOWER(c.profesionalNombre) LIKE LOWER(CONCAT('%', :profesional, '%'))
            ORDER BY c.inicio
            """)
    List<Cita> delRangoPorProfesional(@Param("opticaId") Long opticaId,
                                      @Param("sucursalId") Long sucursalId,
                                      @Param("desde") LocalDateTime desde,
                                      @Param("hasta") LocalDateTime hasta,
                                      @Param("profesional") String profesional);
    @Modifying
    @Query("DELETE FROM Cita c WHERE c.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}