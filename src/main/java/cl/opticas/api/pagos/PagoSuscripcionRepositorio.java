package cl.opticas.api.pagos;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PagoSuscripcionRepositorio extends JpaRepository<PagoSuscripcion, Long> {

    Optional<PagoSuscripcion> findByOpticaIdAndEstado(Long opticaId, EstadoPago estado);

    Optional<PagoSuscripcion> findByPreferenciaId(String preferenciaId);

    Optional<PagoSuscripcion> findByPagoExternoId(String pagoExternoId);

    List<PagoSuscripcion> findByOpticaIdOrderByCreadoEnDesc(Long opticaId);

    List<PagoSuscripcion> findAllByOrderByCreadoEnDesc();
}
