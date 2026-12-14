package cl.opticas.api.dte;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DatosTributariosRepositorio extends JpaRepository<DatosTributarios, Long> {

    /** Borra los datos tributarios de la optica al eliminarla. */
    @Modifying
    @Query("DELETE FROM DatosTributarios d WHERE d.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}
