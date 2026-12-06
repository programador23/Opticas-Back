package cl.opticas.api.sucursales;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SucursalRepositorio extends JpaRepository<Sucursal, Long> {

    List<Sucursal> findByOpticaIdOrderByEsMatrizDescNombreAsc(Long opticaId);

    List<Sucursal> findByOpticaIdAndActivaTrueOrderByEsMatrizDescNombreAsc(Long opticaId);

    Optional<Sucursal> findByIdAndOpticaId(Long id, Long opticaId);

    Optional<Sucursal> findByOpticaIdAndEsMatrizTrue(Long opticaId);

    long countByOpticaIdAndActivaTrue(Long opticaId);

    @Modifying
    @Query("DELETE FROM Sucursal s WHERE s.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}
