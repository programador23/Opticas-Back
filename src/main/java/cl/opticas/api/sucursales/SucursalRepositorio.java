package cl.opticas.api.sucursales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SucursalRepositorio extends JpaRepository<Sucursal, Long> {

    List<Sucursal> findByOpticaIdOrderByEsMatrizDescNombreAsc(Long opticaId);

    List<Sucursal> findByOpticaIdAndActivaTrueOrderByEsMatrizDescNombreAsc(Long opticaId);

    Optional<Sucursal> findByIdAndOpticaId(Long id, Long opticaId);

    Optional<Sucursal> findByOpticaIdAndEsMatrizTrue(Long opticaId);

    long countByOpticaIdAndActivaTrue(Long opticaId);
}
