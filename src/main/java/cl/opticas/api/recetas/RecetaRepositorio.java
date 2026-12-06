package cl.opticas.api.recetas;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RecetaRepositorio extends JpaRepository<Receta, Long>,
        JpaSpecificationExecutor<Receta> {

    Optional<Receta> findByIdAndOpticaId(Long id, Long opticaId);

    List<Receta> findByClienteIdAndOpticaIdOrderByIdDesc(Long clienteId, Long opticaId);

    @Query("SELECT r FROM Receta r WHERE r.opticaId = :opticaId AND r.clienteId = :clienteId "
            + "AND r.estado = 'VIGENTE' ORDER BY r.folioLibro DESC")
    List<Receta> vigentesDeCliente(@Param("opticaId") Long opticaId,
                                   @Param("clienteId") Long clienteId);
    long countByOpticaId(Long opticaId);

    @Modifying
    @Query("DELETE FROM Receta r WHERE r.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);

    /** Busqueda global: folio del libro de recetas. */
    @Query("""
            SELECT r FROM Receta r
            WHERE r.opticaId = :opticaId
              AND CAST(r.folioLibro AS string) LIKE CONCAT('%', :texto, '%')
            ORDER BY r.id DESC
            """)
    List<Receta> buscarParaGlobal(@Param("opticaId") Long opticaId,
                                  @Param("texto") String texto,
                                  org.springframework.data.domain.Pageable limite);
}