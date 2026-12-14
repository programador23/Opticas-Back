package cl.opticas.api.dte;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DocumentoTributarioRepositorio extends JpaRepository<DocumentoTributario, Long> {

    Optional<DocumentoTributario> findByIdAndOpticaId(Long id, Long opticaId);

    /** Documento vigente de una orden: el rechazado no cuenta, se puede reintentar. */
    Optional<DocumentoTributario> findFirstByOrdenIdAndEstadoNotOrderByIdDesc(
            Long ordenId, String estado);

    List<DocumentoTributario> findByOrdenIdOrderByIdDesc(Long ordenId);

    Page<DocumentoTributario> findByOpticaIdOrderByEmitidoEnDesc(Long opticaId, Pageable pageable);

    /** Listado filtrado por estado y/o tipo de documento. */
    Page<DocumentoTributario> findByOpticaIdAndEstadoOrderByEmitidoEnDesc(
            Long opticaId, String estado, Pageable pageable);

    Page<DocumentoTributario> findByOpticaIdAndTipoDteOrderByEmitidoEnDesc(
            Long opticaId, Integer tipoDte, Pageable pageable);

    Page<DocumentoTributario> findByOpticaIdAndEstadoAndTipoDteOrderByEmitidoEnDesc(
            Long opticaId, String estado, Integer tipoDte, Pageable pageable);

    /** Nota de credito vigente que anula un documento. */
    Optional<DocumentoTributario> findFirstByOpticaIdAndReferenciaTipoDteAndReferenciaFolioAndEstadoNot(
            Long opticaId, Integer referenciaTipoDte, Long referenciaFolio, String estado);

    /**
     * Documentos que quedaron en vuelo: se enviaron al SII pero aun no tienen
     * veredicto. El job de sincronizacion los consulta periodicamente.
     */
    List<DocumentoTributario> findByEstadoAndTrackIdIsNotNullOrderByIdAsc(String estado);

    /** Documentos en vuelo de una optica, para la sincronizacion manual. */
    List<DocumentoTributario> findByOpticaIdAndEstadoAndTrackIdIsNotNullOrderByIdAsc(
            Long opticaId, String estado);

    /**
     * Borra los documentos de la optica. Va antes que las ordenes: la columna
     * {@code orden_id} las referencia sin cascada.
     */
    @Modifying
    @Query("DELETE FROM DocumentoTributario d WHERE d.opticaId = :opticaId")
    void deleteByOpticaId(@Param("opticaId") Long opticaId);
}
