package cl.opticas.api.ordenes;

import cl.opticas.api.comun.EstadoOrden;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrdenRepositorio extends JpaRepository<Orden, Long>,
        JpaSpecificationExecutor<Orden> {

    Optional<Orden> findByIdAndOpticaId(Long id, Long opticaId);

    /** Serializa las modificaciones de la orden, incluido su costo total. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Orden o WHERE o.id = :id AND o.opticaId = :opticaId")
    Optional<Orden> bloquearPorIdYOptica(@Param("id") Long id, @Param("opticaId") Long opticaId);

    List<Orden> findByOpticaIdAndClienteIdOrderByIdDesc(Long opticaId, Long clienteId);

    @Query("SELECT COALESCE(SUM(p.montoClp), 0) FROM Pago p "
            + "WHERE p.ordenId = :ordenId AND p.anulado = FALSE")
    long totalPagado(@Param("ordenId") Long ordenId);

    @Query("""
            SELECT o FROM Orden o
            WHERE o.opticaId = :opticaId
              AND o.sucursalId = :sucursalId
              AND o.estado NOT IN ('ENTREGADO', 'ANULADA', 'COTIZACION')
              AND (o.totalClp - (SELECT COALESCE(SUM(p.montoClp), 0) FROM Pago p
                                 WHERE p.ordenId = o.id AND p.anulado = FALSE)) > 0
            ORDER BY o.fechaPrometida
            """)
    List<Orden> conSaldoPendiente(@Param("opticaId") Long opticaId,
                                  @Param("sucursalId") Long sucursalId);

    @Query("""
            SELECT o FROM Orden o
            WHERE o.opticaId = :opticaId
              AND o.sucursalId = :sucursalId
              AND o.estado NOT IN ('COTIZACION', 'ANULADA')
              AND o.creadoEn >= :desde AND o.creadoEn < :hasta
            ORDER BY o.id
            """)
    List<Orden> ventasDelRango(@Param("opticaId") Long opticaId,
                               @Param("sucursalId") Long sucursalId,
                               @Param("desde") LocalDateTime desde,
                               @Param("hasta") LocalDateTime hasta);

    @Query("""
            SELECT o FROM Orden o
            WHERE o.opticaId = :opticaId
              AND o.sucursalId = :sucursalId
              AND o.estado NOT IN ('ENTREGADO', 'ANULADA')
            ORDER BY o.fechaPrometida NULLS LAST, o.numeroOrden
            """)
    List<Orden> activas(@Param("opticaId") Long opticaId,
                        @Param("sucursalId") Long sucursalId);

    /** Cotizaciones creadas antes del limite, candidatas a eliminarse. */
    @Query("""
            SELECT o FROM Orden o
            WHERE o.estado = 'COTIZACION'
              AND o.creadoEn < :limite
            """)
    List<Orden> cotizacionesVencidas(@Param("limite") LocalDateTime limite);
    @Modifying
    @Query("DELETE FROM Orden o WHERE o.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);

    /** Busqueda global: numero de orden. */
    @Query("""
            SELECT o FROM Orden o
            WHERE o.opticaId = :opticaId
              AND CAST(o.numeroOrden AS string) LIKE CONCAT('%', :texto, '%')
            ORDER BY o.id DESC
            """)
    List<Orden> buscarParaGlobal(@Param("opticaId") Long opticaId,
                                 @Param("texto") String texto,
                                 org.springframework.data.domain.Pageable limite);
}