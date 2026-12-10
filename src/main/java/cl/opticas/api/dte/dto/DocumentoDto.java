package cl.opticas.api.dte.dto;

import cl.opticas.api.dte.DocumentoTributario;

import java.time.LocalDateTime;

/** Documento tributario emitido, sin los binarios. */
public record DocumentoDto(
        Long id,
        Long ordenId,
        Long numeroOrden,
        Integer tipoDte,
        Long folio,
        String estado,
        String trackId,
        long netoClp,
        long ivaClp,
        long totalClp,
        String receptorRut,
        String receptorNombre,
        Integer referenciaTipoDte,
        Long referenciaFolio,
        String motivoAnulacion,
        boolean tienePdf,
        /** Hay sobre guardado: el PDF se puede generar o regenerar. */
        boolean tieneSobre,
        String respuestaSii,
        LocalDateTime emitidoEn
) {

    public static DocumentoDto de(DocumentoTributario d, Long numeroOrden) {
        return new DocumentoDto(
                d.getId(),
                d.getOrdenId(),
                numeroOrden,
                d.getTipoDte(),
                d.getFolio(),
                d.getEstado(),
                d.getTrackId(),
                d.getNetoClp(),
                d.getIvaClp(),
                d.getTotalClp(),
                d.getReceptorRut(),
                d.getReceptorNombre(),
                d.getReferenciaTipoDte(),
                d.getReferenciaFolio(),
                d.getMotivoAnulacion(),
                d.getPdfDte() != null && d.getPdfDte().length > 0,
                d.getXmlSobre() != null && d.getXmlSobre().length > 0,
                d.getRespuestaSii(),
                d.getEmitidoEn()
        );
    }
}
