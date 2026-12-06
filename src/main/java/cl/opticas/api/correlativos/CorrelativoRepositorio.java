package cl.opticas.api.correlativos;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CorrelativoRepositorio extends JpaRepository<Correlativo, CorrelativoId> {

    @Modifying
    @Query(value = """
            INSERT INTO correlativos (sucursal_id, tipo, ultimo_folio)
            VALUES (:sucursalId, :tipo, 0)
            ON CONFLICT (sucursal_id, tipo) DO NOTHING
            """, nativeQuery = true)
    void asegurar(@Param("sucursalId") Long sucursalId, @Param("tipo") String tipo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Correlativo c WHERE c.id.sucursalId = :sucursalId AND c.id.tipo = :tipo")
    Optional<Correlativo> bloquearParaActualizar(@Param("sucursalId") Long sucursalId,
                                                 @Param("tipo") String tipo);

    /** Borra los correlativos de todas las sucursales de una optica. */
    @Modifying
    @Query(value = """
            DELETE FROM correlativos
            WHERE sucursal_id IN (SELECT id FROM sucursales WHERE optica_id = :opticaId)
            """, nativeQuery = true)
    void deleteBySucursalOpticaId(@Param("opticaId") Long opticaId);
}
