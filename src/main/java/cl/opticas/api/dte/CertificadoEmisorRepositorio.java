package cl.opticas.api.dte;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CertificadoEmisorRepositorio extends JpaRepository<CertificadoEmisor, Long> {

    /** Borra el certificado digital de la optica al eliminarla. */
    @Modifying
    @Query("DELETE FROM CertificadoEmisor c WHERE c.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}
