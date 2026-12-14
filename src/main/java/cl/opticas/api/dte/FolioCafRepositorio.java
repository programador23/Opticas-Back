package cl.opticas.api.dte;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FolioCafRepositorio extends JpaRepository<FolioCaf, Long> {

    List<FolioCaf> findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(
            Long opticaId, Integer tipoDte);

    /**
     * Reserva el rango con bloqueo pesimista: dos emisiones simultaneas no
     * pueden tomar el mismo folio. Se usa el mismo patron que los
     * correlativos de la optica.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select f from FolioCaf f
            where f.opticaId = :opticaId and f.tipoDte = :tipoDte
              and f.activo = true and f.folioActual <= f.folioHasta
            order by f.folioDesde asc
            """)
    List<FolioCaf> bloqueadosDisponibles(@Param("opticaId") Long opticaId,
                                         @Param("tipoDte") Integer tipoDte);

    Optional<FolioCaf> findFirstByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(
            Long opticaId, Integer tipoDte);

    /** Borra los CAF de la optica al eliminarla. */
    @Modifying
    @Query("DELETE FROM FolioCaf f WHERE f.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}
