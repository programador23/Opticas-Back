package cl.opticas.api.agenda;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProfesionalRepositorio extends JpaRepository<Profesional, Long> {
    List<Profesional> findByOpticaIdOrderByNombreAsc(Long opticaId);
    Optional<Profesional> findByIdAndOpticaId(Long id, Long opticaId);

    /** Profesional que atiende con ese usuario. A lo sumo uno por indice unico. */
    Optional<Profesional> findByUsuarioId(Long usuarioId);

    /**
     * Cuenta las citas y fichas que referencian al profesional. Si no tiene
     * ninguna, se puede borrar junto con su usuario sin perder trazabilidad.
     */
    @Query(value = """
            SELECT (SELECT COUNT(*) FROM citas WHERE profesional_id = :id)
                 + (SELECT COUNT(*) FROM atenciones_clinicas WHERE profesional_id = :id)
            """, nativeQuery = true)
    long contarReferencias(@Param("id") Long id);
    @Modifying
    @Query("DELETE FROM Profesional p WHERE p.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}