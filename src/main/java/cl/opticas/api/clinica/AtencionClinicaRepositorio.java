package cl.opticas.api.clinica;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AtencionClinicaRepositorio extends JpaRepository<AtencionClinica, Long> {

    Optional<AtencionClinica> findByIdAndOpticaId(Long id, Long opticaId);

    List<AtencionClinica> findByClienteIdAndOpticaIdOrderByFechaHoraDesc(Long clienteId, Long opticaId);

    List<AtencionClinica> findByProfesionalIdAndOpticaIdOrderByFechaHoraDesc(
            Long profesionalId, Long opticaId);

    boolean existsByCitaId(Long citaId);
}
