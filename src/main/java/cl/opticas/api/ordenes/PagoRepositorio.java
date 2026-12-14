package cl.opticas.api.ordenes;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PagoRepositorio extends JpaRepository<Pago, Long> {

    List<Pago> findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(Long ordenId);

    @Query("""
            SELECT p FROM Pago p
            WHERE p.opticaId = :opticaId AND p.anulado = FALSE
              AND p.registradoEn >= :desde AND p.registradoEn < :hasta
              AND EXISTS (SELECT 1 FROM Orden o
                          WHERE o.id = p.ordenId AND o.sucursalId = :sucursalId)
            ORDER BY p.registradoEn
            """)
    List<Pago> delRango(@Param("opticaId") Long opticaId,
                        @Param("sucursalId") Long sucursalId,
                        @Param("desde") LocalDateTime desde,
                        @Param("hasta") LocalDateTime hasta);

    /**
     * Borra los abonos de la optica. Va antes que las ordenes: {@code pagos}
     * referencia {@code ordenes} sin cascada, asi que borrar la orden primero
     * rompe la clave foranea.
     */
    @Modifying
    @Query("DELETE FROM Pago p WHERE p.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}
