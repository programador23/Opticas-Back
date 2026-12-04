package cl.opticas.api.auditoria;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditoriaRepositorio extends JpaRepository<AuditoriaAcceso, Long>,
        JpaSpecificationExecutor<AuditoriaAcceso> {
}
