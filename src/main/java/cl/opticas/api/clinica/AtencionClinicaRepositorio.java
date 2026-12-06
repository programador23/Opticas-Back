package cl.opticas.api.clinica;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AtencionClinicaRepositorio extends JpaRepository<AtencionClinica, Long> {

    Optional<AtencionClinica> findByIdAndOpticaId(Long id, Long opticaId);

    List<AtencionClinica> findByClienteIdAndOpticaIdOrderByFechaHoraDesc(Long clienteId, Long opticaId);

    List<AtencionClinica> findByProfesionalIdAndOpticaIdOrderByFechaHoraDesc(
            Long profesionalId, Long opticaId);

    boolean existsByCitaId(Long citaId);

    /** Fichas clinicas del profesional, para decidir si se puede borrar. */
    long countByProfesionalId(Long profesionalId);

    /**
     * Hash anclado en auditoria para una atencion. Es la evidencia
     * independiente: si la fila original se altera, este valor no cambia.
     */
    @Query(value = """
            SELECT hash_evidencia FROM auditoria_acceso
            WHERE recurso = 'atenciones' AND recurso_id = :atencionId
              AND accion = 'FIRMAR' AND hash_evidencia IS NOT NULL
            ORDER BY id ASC LIMIT 1
            """, nativeQuery = true)
    String hashAnclado(@Param("atencionId") Long atencionId);

    /**
     * Atenciones de un profesional filtradas por texto libre sobre el paciente
     * (nombre o RUT) y por diagnostico. El texto vacio no filtra.
     */
    @Query("""
            SELECT a FROM AtencionClinica a
            WHERE a.opticaId = :opticaId
              AND a.profesionalId = :profesionalId
              AND (:texto IS NULL OR a.clienteId IN (
                    SELECT c.id FROM Cliente c
                    WHERE c.opticaId = :opticaId
                      AND (LOWER(c.nombreCompleto) LIKE :patron OR c.rut LIKE :patron)))
            ORDER BY a.fechaHora DESC
            """)
    List<AtencionClinica> buscarDelProfesional(@Param("opticaId") Long opticaId,
                                               @Param("profesionalId") Long profesionalId,
                                               @Param("texto") String texto,
                                               @Param("patron") String patron);

    /**
     * Todas las atenciones de la optica. La usa el master, que no tiene un
     * profesional asociado y necesita ver la pantalla del tecnologo completa.
     */
    @Query("""
            SELECT a FROM AtencionClinica a
            WHERE a.opticaId = :opticaId
              AND (:texto IS NULL OR a.clienteId IN (
                    SELECT c.id FROM Cliente c
                    WHERE c.opticaId = :opticaId
                      AND (LOWER(c.nombreCompleto) LIKE :patron OR c.rut LIKE :patron)))
            ORDER BY a.fechaHora DESC
            """)
    List<AtencionClinica> buscarDeLaOptica(@Param("opticaId") Long opticaId,
                                           @Param("texto") String texto,
                                           @Param("patron") String patron);
    long countByOpticaId(Long opticaId);

    @Modifying
    @Query("DELETE FROM AtencionClinica a WHERE a.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}