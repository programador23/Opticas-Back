package cl.opticas.api.dte;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentoTributarioRepositorio extends JpaRepository<DocumentoTributario, Long> {

    Optional<DocumentoTributario> findByIdAndOpticaId(Long id, Long opticaId);

    /** Documento vigente de una orden: el rechazado no cuenta, se puede reintentar. */
    Optional<DocumentoTributario> findFirstByOrdenIdAndEstadoNotOrderByIdDesc(
            Long ordenId, String estado);

    List<DocumentoTributario> findByOrdenIdOrderByIdDesc(Long ordenId);

    Page<DocumentoTributario> findByOpticaIdOrderByEmitidoEnDesc(Long opticaId, Pageable pageable);

    boolean existsByOpticaIdAndTipoDteAndFolio(Long opticaId, Integer tipoDte, Long folio);

    /** Nota de credito vigente que anula un documento. */
    Optional<DocumentoTributario> findFirstByOpticaIdAndReferenciaTipoDteAndReferenciaFolioAndEstadoNot(
            Long opticaId, Integer referenciaTipoDte, Long referenciaFolio, String estado);
}
