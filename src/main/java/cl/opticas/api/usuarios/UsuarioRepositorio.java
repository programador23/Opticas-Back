package cl.opticas.api.usuarios;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepositorio extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<Usuario> findByOpticaIdOrderByNombreAsc(Long opticaId);

    Optional<Usuario> findByIdAndOpticaId(Long id, Long opticaId);

    /** Usuario asociado a un profesional de agenda. A lo sumo uno por indice unico. */
    Optional<Usuario> findByProfesionalId(Long profesionalId);

    long countByOpticaIdAndRolAndActivoTrue(Long opticaId, String rol);

    /** Usuarios activos de la optica, para validar el tope del plan. */
    long countByOpticaIdAndActivoTrue(Long opticaId);

    /**
     * Cuenta los registros historicos que referencian al usuario. Un usuario con
     * historial no se puede borrar sin romper la trazabilidad del libro MINSAL,
     * las ordenes y la caja; en ese caso solo corresponde desactivarlo.
     */
    @Query(value = """
            SELECT (SELECT COUNT(*) FROM recetas WHERE anulada_por = :id)
                 + (SELECT COUNT(*) FROM ordenes WHERE creado_por = :id)
                 + (SELECT COUNT(*) FROM pagos WHERE registrado_por = :id)
            """, nativeQuery = true)
    long contarReferenciasHistoricas(@Param("id") Long id);
}
