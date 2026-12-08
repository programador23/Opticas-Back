package cl.opticas.api.productos;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface ProductoRepositorio extends JpaRepository<Producto, Long>,
        JpaSpecificationExecutor<Producto> {

    Optional<Producto> findByIdAndOpticaId(Long id, Long opticaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Producto p WHERE p.id = :id AND p.opticaId = :opticaId")
    Optional<Producto> bloquearParaActualizar(@Param("id") Long id, @Param("opticaId") Long opticaId);

    List<Producto> findByOpticaIdAndSucursalIdAndTipoAndActivoTrueOrderByMarcaAscModeloAsc(
            Long opticaId, Long sucursalId, String tipo);

    @Query("""
            SELECT p FROM Producto p
            WHERE p.opticaId = :opticaId AND p.sucursalId = :sucursalId
              AND p.activo = TRUE AND p.stockActual <= p.stockMinimo
            ORDER BY p.stockActual
            """)
    List<Producto> conStockBajo(@Param("opticaId") Long opticaId,
                                @Param("sucursalId") Long sucursalId);
    @Modifying
    @Query("DELETE FROM Producto p WHERE p.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}