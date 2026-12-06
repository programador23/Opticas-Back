package cl.opticas.api.clientes;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface ClienteRepositorio extends JpaRepository<Cliente, Long>,
        JpaSpecificationExecutor<Cliente> {

    Optional<Cliente> findByOpticaIdAndRut(Long opticaId, String rut);

    Optional<Cliente> findByIdAndOpticaId(Long id, Long opticaId);
    @Modifying
    @Query("DELETE FROM Cliente c WHERE c.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}