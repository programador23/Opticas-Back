package cl.opticas.api.dte;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.dte.dto.DocumentoDto;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Emision de boletas electronicas.
 *
 * <p>El flujo es manual y con confirmacion: emitir es irreversible, asi que
 * nunca se dispara solo. Se ofrece en el momento del cobro, que es cuando el
 * cliente espera su boleta.
 *
 * <p>Los montos y los datos del receptor se congelan al emitir. Si despues
 * cambia el precio de la orden, el documento ya timbrado no se altera.
 */
@Service
public class ServicioDte {

    private static final Logger registro = LoggerFactory.getLogger(ServicioDte.class);

    /** Tasa de IVA vigente en Chile. */
    static final double TASA_IVA = 0.19;

    private final DocumentoTributarioRepositorio documentoRepositorio;
    private final OrdenRepositorio ordenRepositorio;
    private final ClienteRepositorio clienteRepositorio;
    private final OpticaRepositorio opticaRepositorio;
    private final ServicioTributario servicioTributario;
    private final ServicioFolios servicioFolios;
    private final ClienteSimpleApi clienteSimpleApi;

    public ServicioDte(DocumentoTributarioRepositorio documentoRepositorio,
                       OrdenRepositorio ordenRepositorio,
                       ClienteRepositorio clienteRepositorio,
                       OpticaRepositorio opticaRepositorio,
                       ServicioTributario servicioTributario,
                       ServicioFolios servicioFolios,
                       ClienteSimpleApi clienteSimpleApi) {
        this.documentoRepositorio = documentoRepositorio;
        this.ordenRepositorio = ordenRepositorio;
        this.clienteRepositorio = clienteRepositorio;
        this.opticaRepositorio = opticaRepositorio;
        this.servicioTributario = servicioTributario;
        this.servicioFolios = servicioFolios;
        this.clienteSimpleApi = clienteSimpleApi;
    }

    /**
     * Emite la boleta de una orden.
     *
     * <p>Se permite emitir desde LISTO_PARA_ENTREGA en adelante: en la practica
     * el cliente paga y pide su boleta antes de retirar los lentes.
     */
    @Transactional
    public DocumentoDto emitir(Long opticaId, Long ordenId) {
        servicioTributario.exigirPuedeEmitir(opticaId);

        Orden orden = ordenRepositorio.findByIdAndOpticaId(ordenId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Orden no encontrada"));

        if (orden.getEstado() == EstadoOrden.COTIZACION) {
            throw ApiException.conflicto(
                    "Una cotizacion no se puede facturar. Confirme la venta primero.");
        }
        if (orden.getEstado() == EstadoOrden.ANULADA) {
            throw ApiException.conflicto("Una orden anulada no se puede facturar");
        }
        if (orden.getTotalClp() <= 0) {
            throw ApiException.conflicto("La orden no tiene monto para facturar");
        }

        documentoRepositorio.findFirstByOrdenIdAndEstadoNotOrderByIdDesc(
                        ordenId, "RECHAZADO")
                .ifPresent(existente -> {
                    throw ApiException.conflicto(
                            "La orden ya tiene la boleta folio " + existente.getFolio());
                });

        Cliente cliente = clienteRepositorio.findByIdAndOpticaId(orden.getClienteId(), opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado"));
        if (cliente.getRut() == null || cliente.getRut().isBlank()) {
            throw ApiException.solicitudInvalida(
                    "El cliente no tiene RUT registrado. La boleta lo exige.");
        }

        DatosTributarios datos = servicioTributario.datosObligatorios(opticaId);
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));

        long total = orden.getTotalClp();
        long neto = Math.round(total / (1 + TASA_IVA));
        long iva = total - neto;

        long folio = servicioFolios.reservarSiguiente(
                opticaId, DocumentoTributario.BOLETA_ELECTRONICA);

        DocumentoTributario documento = new DocumentoTributario();
        documento.setOpticaId(opticaId);
        documento.setOrdenId(ordenId);
        documento.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        documento.setFolio(folio);
        documento.setEstado("PENDIENTE");
        documento.setNetoClp(neto);
        documento.setIvaClp(iva);
        documento.setTotalClp(total);
        documento.setReceptorRut(cliente.getRut());
        documento.setReceptorNombre(cliente.getNombreCompleto());
        documento.setEmitidoEn(LocalDateTime.now());
        documento.setActualizadoEn(LocalDateTime.now());

        String xml = construirXml(optica, datos, documento, orden);
        documento.setXmlDte(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        try {
            String trackId = clienteSimpleApi.enviarDte(xml);
            documento.setTrackId(trackId);
            documento.setEstado("ENVIADO");
        } catch (RuntimeException ex) {
            // El folio se libera con el rollback: no se quema un numero del SII.
            registro.warn("No fue posible enviar la boleta de la orden {}: {}",
                    ordenId, ex.getMessage());
            throw ex;
        }

        DocumentoTributario guardado = documentoRepositorio.save(documento);
        return DocumentoDto.de(guardado, orden.getNumeroOrden());
    }

    /**
     * Construye el XML del DTE segun el formato del SII.
     *
     * <p>La firma electronica se delega a SimpleAPI: el certificado viaja en
     * la peticion y el servicio devuelve el documento timbrado. Construir y
     * firmar el XML completo en el backend requeriria replicar el esquema
     * completo del SII, que cambia con cada resolucion.
     */
    private String construirXml(Optica optica, DatosTributarios datos,
                                DocumentoTributario documento, Orden orden) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        xml.append("<DTE version=\"1.0\">");
        xml.append("<Documento ID=\"F").append(documento.getFolio()).append("T")
                .append(documento.getTipoDte()).append("\">");
        xml.append("<Encabezado>");
        xml.append("<IdDoc>");
        xml.append("<TipoDTE>").append(documento.getTipoDte()).append("</TipoDTE>");
        xml.append("<Folio>").append(documento.getFolio()).append("</Folio>");
        xml.append("<FchEmis>").append(documento.getEmitidoEn().toLocalDate()).append("</FchEmis>");
        xml.append("</IdDoc>");
        xml.append("<Emisor>");
        xml.append("<RUTEmisor>").append(escapar(optica.getRutEmpresa())).append("</RUTEmisor>");
        xml.append("<RznSocEmisor>").append(escapar(datos.getRazonSocial())).append("</RznSocEmisor>");
        xml.append("<GiroEmisor>").append(escapar(datos.getGiroSii())).append("</GiroEmisor>");
        xml.append("<Acteco>").append(datos.getActeco()).append("</Acteco>");
        xml.append("<CdgSIISucur>").append(datos.getCodigoSucursal()).append("</CdgSIISucur>");
        xml.append("<DirOrigen>").append(escapar(datos.getDireccion())).append("</DirOrigen>");
        xml.append("<CmnaOrigen>").append(escapar(datos.getComuna())).append("</CmnaOrigen>");
        xml.append("</Emisor>");
        xml.append("<Receptor>");
        xml.append("<RUTRecep>").append(escapar(documento.getReceptorRut())).append("</RUTRecep>");
        xml.append("<RznSocRecep>").append(escapar(documento.getReceptorNombre()))
                .append("</RznSocRecep>");
        xml.append("</Receptor>");
        xml.append("<Totales>");
        xml.append("<MntNeto>").append(documento.getNetoClp()).append("</MntNeto>");
        xml.append("<TasaIVA>19</TasaIVA>");
        xml.append("<IVA>").append(documento.getIvaClp()).append("</IVA>");
        xml.append("<MntTotal>").append(documento.getTotalClp()).append("</MntTotal>");
        xml.append("</Totales>");
        xml.append("</Encabezado>");
        xml.append("<Detalle>");
        xml.append("<NroLinDet>1</NroLinDet>");
        xml.append("<NmbItem>").append(escapar("Servicios opticos orden N° "
                + orden.getNumeroOrden())).append("</NmbItem>");
        xml.append("<QtyItem>1</QtyItem>");
        xml.append("<PrcItem>").append(documento.getTotalClp()).append("</PrcItem>");
        xml.append("<MontoItem>").append(documento.getTotalClp()).append("</MontoItem>");
        xml.append("</Detalle>");
        xml.append("</Documento>");
        xml.append("</DTE>");
        return xml.toString();
    }

    /**
     * Anula una boleta emitiendo una nota de credito (DTE tipo 61).
     *
     * <p>La boleta original no se modifica: el SII exige que el documento
     * anulado siga existiendo y que la anulacion quede como un documento
     * nuevo que lo referencia. La boleta pasa a ANULADO para que no se pueda
     * volver a anular.
     */
    @Transactional
    public DocumentoDto anular(Long opticaId, Long documentoId, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw ApiException.solicitudInvalida("Debe registrar el motivo de la anulacion");
        }
        if (motivo.length() > 200) {
            throw ApiException.solicitudInvalida("El motivo no puede superar los 200 caracteres");
        }
        servicioTributario.exigirPuedeEmitir(opticaId);

        DocumentoTributario original = documentoRepositorio
                .findByIdAndOpticaId(documentoId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Documento no encontrado"));

        if (original.getTipoDte() != DocumentoTributario.BOLETA_ELECTRONICA) {
            throw ApiException.conflicto("Solo se pueden anular boletas electronicas");
        }
        if ("ANULADO".equals(original.getEstado())) {
            throw ApiException.conflicto("La boleta ya fue anulada");
        }
        if (!"ACEPTADO".equals(original.getEstado())) {
            throw ApiException.conflicto(
                    "Solo se puede anular una boleta aceptada por el SII. Estado actual: "
                            + original.getEstado());
        }
        documentoRepositorio
                .findFirstByOpticaIdAndReferenciaTipoDteAndReferenciaFolioAndEstadoNot(
                        opticaId, original.getTipoDte(), original.getFolio(), "RECHAZADO")
                .ifPresent(nota -> {
                    throw ApiException.conflicto(
                            "La boleta ya tiene una nota de credito folio " + nota.getFolio());
                });

        DatosTributarios datos = servicioTributario.datosObligatorios(opticaId);
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));

        long folio = servicioFolios.reservarSiguiente(
                opticaId, DocumentoTributario.NOTA_CREDITO);

        DocumentoTributario nota = new DocumentoTributario();
        nota.setOpticaId(opticaId);
        nota.setOrdenId(original.getOrdenId());
        nota.setTipoDte(DocumentoTributario.NOTA_CREDITO);
        nota.setFolio(folio);
        nota.setEstado("PENDIENTE");
        nota.setNetoClp(original.getNetoClp());
        nota.setIvaClp(original.getIvaClp());
        nota.setTotalClp(original.getTotalClp());
        nota.setReceptorRut(original.getReceptorRut());
        nota.setReceptorNombre(original.getReceptorNombre());
        nota.setReferenciaTipoDte(original.getTipoDte());
        nota.setReferenciaFolio(original.getFolio());
        nota.setMotivoAnulacion(motivo.trim());
        nota.setEmitidoEn(LocalDateTime.now());
        nota.setActualizadoEn(LocalDateTime.now());

        String xml = construirXmlNotaCredito(optica, datos, nota, original);
        nota.setXmlDte(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        String trackId = clienteSimpleApi.enviarDte(xml);
        nota.setTrackId(trackId);
        nota.setEstado("ENVIADO");

        original.setEstado("ANULADO");
        original.setActualizadoEn(LocalDateTime.now());
        documentoRepositorio.save(original);

        DocumentoTributario guardada = documentoRepositorio.save(nota);
        return DocumentoDto.de(guardada, null);
    }

    /**
     * XML de la nota de credito. Referencia el documento original en
     * {@code <Referencia>}, que es lo que el SII usa para vincular ambos.
     */
    private String construirXmlNotaCredito(Optica optica, DatosTributarios datos,
                                           DocumentoTributario nota,
                                           DocumentoTributario original) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        xml.append("<DTE version=\"1.0\">");
        xml.append("<Documento ID=\"F").append(nota.getFolio()).append("T")
                .append(nota.getTipoDte()).append("\">");
        xml.append("<Encabezado>");
        xml.append("<IdDoc>");
        xml.append("<TipoDTE>").append(nota.getTipoDte()).append("</TipoDTE>");
        xml.append("<Folio>").append(nota.getFolio()).append("</Folio>");
        xml.append("<FchEmis>").append(nota.getEmitidoEn().toLocalDate()).append("</FchEmis>");
        xml.append("</IdDoc>");
        xml.append("<Emisor>");
        xml.append("<RUTEmisor>").append(escapar(optica.getRutEmpresa())).append("</RUTEmisor>");
        xml.append("<RznSocEmisor>").append(escapar(datos.getRazonSocial())).append("</RznSocEmisor>");
        xml.append("<GiroEmisor>").append(escapar(datos.getGiroSii())).append("</GiroEmisor>");
        xml.append("<Acteco>").append(datos.getActeco()).append("</Acteco>");
        xml.append("<CdgSIISucur>").append(datos.getCodigoSucursal()).append("</CdgSIISucur>");
        xml.append("<DirOrigen>").append(escapar(datos.getDireccion())).append("</DirOrigen>");
        xml.append("<CmnaOrigen>").append(escapar(datos.getComuna())).append("</CmnaOrigen>");
        xml.append("</Emisor>");
        xml.append("<Receptor>");
        xml.append("<RUTRecep>").append(escapar(nota.getReceptorRut())).append("</RUTRecep>");
        xml.append("<RznSocRecep>").append(escapar(nota.getReceptorNombre()))
                .append("</RznSocRecep>");
        xml.append("</Receptor>");
        xml.append("<Totales>");
        xml.append("<MntNeto>").append(nota.getNetoClp()).append("</MntNeto>");
        xml.append("<TasaIVA>19</TasaIVA>");
        xml.append("<IVA>").append(nota.getIvaClp()).append("</IVA>");
        xml.append("<MntTotal>").append(nota.getTotalClp()).append("</MntTotal>");
        xml.append("</Totales>");
        xml.append("</Encabezado>");
        xml.append("<Detalle>");
        xml.append("<NroLinDet>1</NroLinDet>");
        xml.append("<NmbItem>").append(escapar("Anulacion boleta folio "
                + original.getFolio())).append("</NmbItem>");
        xml.append("<QtyItem>1</QtyItem>");
        xml.append("<PrcItem>").append(nota.getTotalClp()).append("</PrcItem>");
        xml.append("<MontoItem>").append(nota.getTotalClp()).append("</MontoItem>");
        xml.append("</Detalle>");
        xml.append("<Referencia>");
        xml.append("<NroLinRef>1</NroLinRef>");
        xml.append("<TpoDocRef>").append(original.getTipoDte()).append("</TpoDocRef>");
        xml.append("<FolioRef>").append(original.getFolio()).append("</FolioRef>");
        xml.append("<FchRef>").append(original.getEmitidoEn().toLocalDate()).append("</FchRef>");
        // Codigo 1 = anula el documento completo.
        xml.append("<CodRef>1</CodRef>");
        xml.append("<RazonRef>").append(escapar(nota.getMotivoAnulacion())).append("</RazonRef>");
        xml.append("</Referencia>");
        xml.append("</Documento>");
        xml.append("</DTE>");
        return xml.toString();
    }

    private String escapar(String valor) {
        if (valor == null) return "";
        return valor.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    @Transactional(readOnly = true)
    public DocumentoDto obtener(Long opticaId, Long documentoId) {
        DocumentoTributario documento = documentoRepositorio
                .findByIdAndOpticaId(documentoId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Documento no encontrado"));
        Long numeroOrden = documento.getOrdenId() == null ? null
                : ordenRepositorio.findById(documento.getOrdenId())
                        .map(Orden::getNumeroOrden).orElse(null);
        return DocumentoDto.de(documento, numeroOrden);
    }

    @Transactional(readOnly = true)
    public List<DocumentoDto> deOrden(Long opticaId, Long ordenId) {
        return documentoRepositorio.findByOrdenIdOrderByIdDesc(ordenId).stream()
                .filter(d -> d.getOpticaId().equals(opticaId))
                .map(d -> DocumentoDto.de(d, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] pdf(Long opticaId, Long documentoId) {
        DocumentoTributario documento = documentoRepositorio
                .findByIdAndOpticaId(documentoId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Documento no encontrado"));
        if (documento.getPdfDte() == null || documento.getPdfDte().length == 0) {
            throw ApiException.noEncontrado("El PDF aun no esta disponible");
        }
        return documento.getPdfDte();
    }

    /**
     * Genera el PDF del documento y lo guarda.
     *
     * <p>Se guarda en la base y no se regenera en cada descarga: SimpleAPI no
     * almacena documentos, y cada generacion consume una peticion de la cuota.
     */
    @Transactional
    public byte[] generarPdf(Long opticaId, Long documentoId) {
        DocumentoTributario documento = documentoRepositorio
                .findByIdAndOpticaId(documentoId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Documento no encontrado"));

        if (documento.getPdfDte() != null && documento.getPdfDte().length > 0) {
            return documento.getPdfDte();
        }
        if (documento.getTrackId() == null || documento.getTrackId().isBlank()) {
            throw ApiException.conflicto(
                    "El documento aun no fue enviado al SII. No hay PDF que generar.");
        }

        byte[] pdf = clienteSimpleApi.obtenerPdf(documento.getTrackId());
        documento.setPdfDte(pdf);
        documento.setActualizadoEn(LocalDateTime.now());
        documentoRepositorio.save(documento);
        return pdf;
    }

    /**
     * Consulta el estado en el SII y actualiza el documento. Se llama desde
     * la vista del documento mientras el estado sea ENVIADO.
     */
    @Transactional
    public DocumentoDto actualizarEstado(Long opticaId, Long documentoId) {
        DocumentoTributario documento = documentoRepositorio
                .findByIdAndOpticaId(documentoId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Documento no encontrado"));
        if (documento.getTrackId() == null || documento.getTrackId().isBlank()) {
            return DocumentoDto.de(documento, null);
        }
        if (!"ENVIADO".equals(documento.getEstado())) {
            return DocumentoDto.de(documento, null);
        }

        ClienteSimpleApi.EstadoEnvio estado = clienteSimpleApi
                .consultarEstado(documento.getTrackId());
        documento.setRespuestaSii(estado.detalle());
        documento.setActualizadoEn(LocalDateTime.now());

        switch (estado.estado().toUpperCase()) {
            case "ACEPTADO", "EPR" -> documento.setEstado("ACEPTADO");
            case "RECHAZADO", "RCT", "RFR" -> documento.setEstado("RECHAZADO");
            default -> {
                // Sigue pendiente: el SII puede demorar en responder.
            }
        }
        documentoRepositorio.save(documento);
        return DocumentoDto.de(documento, null);
    }
}
