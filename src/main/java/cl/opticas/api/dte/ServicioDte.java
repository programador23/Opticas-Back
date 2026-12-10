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
import cl.opticas.api.ordenes.Pago;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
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

    /** Tasa de IVA vigente en Chile. */
    static final double TASA_IVA = 0.19;

    private final DocumentoTributarioRepositorio documentoRepositorio;
    private final OrdenRepositorio ordenRepositorio;
    private final ClienteRepositorio clienteRepositorio;
    private final OpticaRepositorio opticaRepositorio;
    private final ServicioTributario servicioTributario;
    private final ServicioFolios servicioFolios;
    private final ServicioCertificados servicioCertificados;
    private final ClienteSimpleApi clienteSimpleApi;
    private final PagoRepositorio pagoRepositorio;
    private final ServicioTimbre servicioTimbre;
    private final ServicioTicketImagen servicioTicketImagen;

    public ServicioDte(DocumentoTributarioRepositorio documentoRepositorio,
                       OrdenRepositorio ordenRepositorio,
                       ClienteRepositorio clienteRepositorio,
                       OpticaRepositorio opticaRepositorio,
                       ServicioTributario servicioTributario,
                       ServicioFolios servicioFolios,
                       ServicioCertificados servicioCertificados,
                       ClienteSimpleApi clienteSimpleApi,
                       PagoRepositorio pagoRepositorio,
                       ServicioTimbre servicioTimbre,
                       ServicioTicketImagen servicioTicketImagen) {
        this.documentoRepositorio = documentoRepositorio;
        this.ordenRepositorio = ordenRepositorio;
        this.clienteRepositorio = clienteRepositorio;
        this.opticaRepositorio = opticaRepositorio;
        this.servicioTributario = servicioTributario;
        this.servicioFolios = servicioFolios;
        this.servicioCertificados = servicioCertificados;
        this.clienteSimpleApi = clienteSimpleApi;
        this.pagoRepositorio = pagoRepositorio;
        this.servicioTimbre = servicioTimbre;
        this.servicioTicketImagen = servicioTicketImagen;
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

        // Bloqueo pesimista: dos clics simultaneos no pueden pasar los dos la
        // validacion de "ya tiene boleta" y consumir dos folios ante el SII.
        Orden orden = ordenRepositorio.bloquearPorIdYOptica(ordenId, opticaId)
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

        // La boleta es el respaldo del pago: no se emite mientras haya saldo.
        long abonado = pagoRepositorio
                .findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(ordenId).stream()
                .mapToLong(Pago::getMontoClp)
                .sum();
        long saldo = Math.max(orden.getTotalClp() - abonado, 0);
        if (saldo > 0) {
            throw ApiException.conflicto(
                    "La orden tiene un saldo pendiente de $" + saldo
                            + ". Cobre el total antes de emitir la boleta.");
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

        byte[] certificado = servicioCertificados.archivoDescifrado(opticaId);
        String clave = servicioCertificados.claveDescifrada(opticaId);
        byte[] caf = servicioFolios.cafVigente(opticaId, DocumentoTributario.BOLETA_ELECTRONICA);

        // Paso 1: SimpleAPI timbra y firma el DTE.
        String jsonDte = construirJsonDte(optica, datos, documento, cliente, clave);
        String xmlDte = clienteSimpleApi.generarDte(jsonDte, certificado, caf);
        documento.setXmlDte(xmlDte.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        // Paso 2: se arma el sobre EnvioBOLETA.
        String jsonSobre = construirJsonSobre(optica, datos, clave);
        String sobre = clienteSimpleApi.generarSobre(jsonSobre, certificado,
                xmlDte.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        // Se guarda: SimpleAPI arma el PDF desde el sobre, no desde el DTE.
        documento.setXmlSobre(sobre.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        // Paso 3: se envia al SII.
        String trackId = clienteSimpleApi.enviarAlSii(certificado, optica.getRutEmpresa(),
                clave, sobre.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        documento.setTrackId(trackId);
        documento.setEstado("ENVIADO");

        DocumentoTributario guardado = documentoRepositorio.save(documento);
        return DocumentoDto.de(guardado, orden.getNumeroOrden());
    }

    /**
     * JSON que SimpleAPI espera en {@code /api/v1/dte/generar}.
     *
     * <p>La boleta (tipo 39) usa nombres de campo distintos a la factura:
     * {@code RazonSocialBoleta} y {@code GiroBoleta} en vez de
     * {@code RazonSocial} y {@code Giro}.
     */
    private String construirJsonDte(Optica optica, DatosTributarios datos,
                                    DocumentoTributario documento, Cliente cliente,
                                    String clavePfx) {
        StringBuilder json = new StringBuilder();
        json.append("{\"Documento\":{");
        json.append("\"Encabezado\":{");
        json.append("\"IdentificacionDTE\":{");
        json.append("\"TipoDTE\":").append(documento.getTipoDte()).append(",");
        json.append("\"Folio\":").append(documento.getFolio()).append(",");
        json.append("\"FechaEmision\":\"").append(documento.getEmitidoEn().toLocalDate())
                .append("\",");
        // 3 = boleta de venta y servicios.
        json.append("\"IndicadorServicio\":3},");
        json.append("\"Emisor\":{");
        json.append("\"Rut\":\"").append(escaparJson(optica.getRutEmpresa())).append("\",");
        json.append("\"RazonSocialBoleta\":\"").append(escaparJson(datos.getRazonSocial()))
                .append("\",");
        json.append("\"GiroBoleta\":\"").append(escaparJson(datos.getGiroSii())).append("\",");
        json.append("\"DireccionOrigen\":\"").append(escaparJson(datos.getDireccion()))
                .append("\",");
        json.append("\"ComunaOrigen\":\"").append(escaparJson(datos.getComuna())).append("\"},");
        json.append("\"Receptor\":{");
        json.append("\"Rut\":\"").append(escaparJson(documento.getReceptorRut())).append("\",");
        json.append("\"RazonSocial\":\"").append(escaparJson(documento.getReceptorNombre()))
                .append("\"");
        if (cliente.getTelefonoWhatsapp() != null && !cliente.getTelefonoWhatsapp().isBlank()) {
            json.append(",\"Contacto\":\"").append(escaparJson(cliente.getTelefonoWhatsapp()))
                    .append("\"");
        }
        json.append("},");
        json.append("\"Totales\":{");
        json.append("\"MontoNeto\":").append(documento.getNetoClp()).append(",");
        json.append("\"IVA\":").append(documento.getIvaClp()).append(",");
        json.append("\"MontoTotal\":").append(documento.getTotalClp()).append("}");
        json.append("},");
        json.append("\"Detalles\":[{");
        json.append("\"IndicadorExento\":0,");
        json.append("\"Nombre\":\"").append(escaparJson("Servicios opticos")).append("\",");
        json.append("\"Descripcion\":\"").append(escaparJson("Orden NÃ‚Â° "
                + documento.getOrdenId())).append("\",");
        json.append("\"Cantidad\":1.0,");
        json.append("\"UnidadMedida\":\"un\",");
        json.append("\"Precio\":").append(documento.getTotalClp()).append(".0,");
        json.append("\"Descuento\":0,");
        json.append("\"Recargo\":0,");
        json.append("\"MontoItem\":").append(documento.getTotalClp());
        json.append("}]},");
        json.append("\"Certificado\":{");
        json.append("\"Rut\":\"").append(escaparJson(optica.getRutEmpresa())).append("\",");
        json.append("\"Password\":\"").append(escaparJson(clavePfx)).append("\"}}");
        return json.toString();
    }

    /** JSON que SimpleAPI espera en {@code /api/v1/envio/generar}. */
    private String construirJsonSobre(Optica optica, DatosTributarios datos, String clavePfx) {
        return "{\"Certificado\":{"
                + "\"Password\":\"" + escaparJson(clavePfx) + "\","
                + "\"Rut\":\"" + escaparJson(optica.getRutEmpresa()) + "\"},"
                + "\"Caratula\":{"
                + "\"RutEmisor\":\"" + escaparJson(optica.getRutEmpresa()) + "\","
                // El SII recibe los envios de boleta en este RUT fijo.
                + "\"RutReceptor\":\"60803000-K\","
                + "\"FechaResolucion\":\"" + LocalDate.now() + "\","
                + "\"NumeroResolucion\":0}}";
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
        // La nota no hereda la orden: el indice unico ux_documentos_orden_vigente
        // admite una sola fila vigente por orden, y la boleta original sigue
        // vigente como ANULADO. La nota se vincula por referencia_tipo_dte y
        // referencia_folio, que es como el SII la asocia.
        nota.setOrdenId(null);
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

        byte[] certificado = servicioCertificados.archivoDescifrado(opticaId);
        String clave = servicioCertificados.claveDescifrada(opticaId);
        byte[] caf = servicioFolios.cafVigente(opticaId, DocumentoTributario.NOTA_CREDITO);

        String jsonDte = construirJsonNotaCredito(optica, datos, nota, original, clave);
        String xmlDte = clienteSimpleApi.generarDte(jsonDte, certificado, caf);
        nota.setXmlDte(xmlDte.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        String jsonSobre = construirJsonSobre(optica, datos, clave);
        String sobre = clienteSimpleApi.generarSobre(jsonSobre, certificado,
                xmlDte.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        nota.setXmlSobre(sobre.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        String trackId = clienteSimpleApi.enviarAlSii(certificado, optica.getRutEmpresa(),
                clave, sobre.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        nota.setTrackId(trackId);
        nota.setEstado("ENVIADO");

        original.setEstado("ANULADO");
        original.setActualizadoEn(LocalDateTime.now());
        documentoRepositorio.save(original);

        DocumentoTributario guardada = documentoRepositorio.save(nota);
        return DocumentoDto.de(guardada, null);
    }

    /**
     * JSON de la nota de credito. Referencia el documento original en
     * {@code Referencias}, que es lo que el SII usa para vincular ambos.
     */
    private String construirJsonNotaCredito(Optica optica, DatosTributarios datos,
                                            DocumentoTributario nota,
                                            DocumentoTributario original, String clavePfx) {
        StringBuilder json = new StringBuilder();
        json.append("{\"Documento\":{");
        json.append("\"Encabezado\":{");
        json.append("\"IdentificacionDTE\":{");
        json.append("\"TipoDTE\":").append(nota.getTipoDte()).append(",");
        json.append("\"Folio\":").append(nota.getFolio()).append(",");
        json.append("\"FechaEmision\":\"").append(nota.getEmitidoEn().toLocalDate())
                .append("\",");
        json.append("\"IndicadorServicio\":3},");
        json.append("\"Emisor\":{");
        json.append("\"Rut\":\"").append(escaparJson(optica.getRutEmpresa())).append("\",");
        json.append("\"RazonSocialBoleta\":\"").append(escaparJson(datos.getRazonSocial()))
                .append("\",");
        json.append("\"GiroBoleta\":\"").append(escaparJson(datos.getGiroSii())).append("\",");
        json.append("\"DireccionOrigen\":\"").append(escaparJson(datos.getDireccion()))
                .append("\",");
        json.append("\"ComunaOrigen\":\"").append(escaparJson(datos.getComuna())).append("\"},");
        json.append("\"Receptor\":{");
        json.append("\"Rut\":\"").append(escaparJson(nota.getReceptorRut())).append("\",");
        json.append("\"RazonSocial\":\"").append(escaparJson(nota.getReceptorNombre()))
                .append("\"},");
        json.append("\"Totales\":{");
        json.append("\"MontoNeto\":").append(nota.getNetoClp()).append(",");
        json.append("\"IVA\":").append(nota.getIvaClp()).append(",");
        json.append("\"MontoTotal\":").append(nota.getTotalClp()).append("}");
        json.append("},");
        json.append("\"Detalles\":[{");
        json.append("\"IndicadorExento\":0,");
        json.append("\"Nombre\":\"").append(escaparJson("Anulacion boleta")).append("\",");
        json.append("\"Descripcion\":\"").append(escaparJson("Anula boleta folio "
                + original.getFolio())).append("\",");
        json.append("\"Cantidad\":1.0,");
        json.append("\"UnidadMedida\":\"un\",");
        json.append("\"Precio\":").append(nota.getTotalClp()).append(".0,");
        json.append("\"Descuento\":0,");
        json.append("\"Recargo\":0,");
        json.append("\"MontoItem\":").append(nota.getTotalClp());
        json.append("}],");
        json.append("\"Referencias\":[{");
        json.append("\"TipoDocumento\":\"").append(original.getTipoDte()).append("\",");
        json.append("\"Folio\":").append(original.getFolio()).append(",");
        json.append("\"Fecha\":\"").append(original.getEmitidoEn().toLocalDate()).append("\",");
        // Codigo 1 = anula el documento completo.
        json.append("\"Codigo\":1,");
        json.append("\"Razon\":\"").append(escaparJson(nota.getMotivoAnulacion())).append("\"");
        json.append("}]},");
        json.append("\"Certificado\":{");
        json.append("\"Rut\":\"").append(escaparJson(optica.getRutEmpresa())).append("\",");
        json.append("\"Password\":\"").append(escaparJson(clavePfx)).append("\"}}");
        return json.toString();
    }

    /** Escapa un valor para incrustarlo en un JSON armado a mano. */
    private String escaparJson(String valor) {
        if (valor == null) return "";
        return valor.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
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

    /**
         * Arma el ticket de una orden como imagen monocroma de 72 mm para la termica.
     *
     * <p>Se genera en el servidor y no en el navegador porque el PDF417 tiene
     * que caer en puntos enteros del cabezal. El navegador ubica cada elemento
     * en coordenadas fraccionarias y antialiasa los bordes: medido en Chromium
     * a 203 dpi, el timbre salia con 41,8% de pixeles grises. Aca cada racha se
     * dibuja en coordenadas enteras y el driver la copia sin remuestrear.
     *
     * <p>El timbre se toma del XML guardado al emitir: el TED se calcula con la
     * llave del CAF en ese momento y no cambia despues, asi que no hay que
     * volver a consultar al SII ni gastar cuota de SimpleAPI.
     *
     * @param documentoId boleta emitida, o {@code null} para el comprobante no
     *                    fiscal (que no lleva timbre)
     */
    @Transactional(readOnly = true)
    public byte[] ticket(Long opticaId, Long ordenId, Long documentoId) {
        Orden orden = ordenRepositorio.findByIdAndOpticaId(ordenId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Orden no encontrada"));
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        Cliente cliente = clienteRepositorio
                .findByIdAndOpticaId(orden.getClienteId(), opticaId)
                .orElse(null);
        List<Pago> pagos = pagoRepositorio
                .findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(ordenId);

        DocumentoTributario documento = null;
        ServicioTimbre.Codigo timbre = null;
        if (documentoId != null) {
            documento = documentoRepositorio.findByIdAndOpticaId(documentoId, opticaId)
                    .orElseThrow(() -> ApiException.noEncontrado("Documento no encontrado"));
            if (documento.getXmlDte() != null && documento.getXmlDte().length > 0) {
                timbre = servicioTimbre.codigo(documento.getXmlDte());
            }
        }
        return servicioTicketImagen.generar(optica, orden, cliente, pagos, documento, timbre);
    }

    @Transactional(readOnly = true)
    public List<DocumentoDto> deOrden(Long opticaId, Long ordenId) {
        return documentoRepositorio.findByOrdenIdOrderByIdDesc(ordenId).stream()
                .filter(d -> d.getOpticaId().equals(opticaId))
                .map(d -> DocumentoDto.de(d, null))
                .toList();
    }

    /**
     * Listado paginado de documentos de la optica, del mas reciente al mas
     * antiguo. Es la vista de "Boletas" del menu de operacion.
     */
    @Transactional(readOnly = true)
    public PaginaDocumentos listar(Long opticaId, int pagina, int tamano) {
        int tam = Math.min(Math.max(tamano, 1), 100);
        Pageable paginacion = PageRequest.of(Math.max(pagina, 0), tam,
                Sort.by(Sort.Direction.DESC, "emitidoEn"));
        Page<DocumentoTributario> resultado = documentoRepositorio
                .findByOpticaIdOrderByEmitidoEnDesc(opticaId, paginacion);

        List<DocumentoDto> contenido = resultado.getContent().stream()
                .map(d -> DocumentoDto.de(d, numeroOrdenDe(d)))
                .toList();
        return new PaginaDocumentos(contenido, resultado.getNumber(),
                resultado.getTotalPages(), resultado.getTotalElements());
    }

    private Long numeroOrdenDe(DocumentoTributario documento) {
        if (documento.getOrdenId() == null) return null;
        return ordenRepositorio.findById(documento.getOrdenId())
                .map(Orden::getNumeroOrden).orElse(null);
    }

    /** Pagina de documentos con los totales que necesita el paginador. */
    public record PaginaDocumentos(
            List<DocumentoDto> contenido,
            int pagina,
            int totalPaginas,
            long total
    ) {
    }

    /**
     * Genera el PDF del documento y lo guarda.
     *
     * <p>Se guarda en la base y no se regenera en cada descarga: SimpleAPI no
     * almacena documentos, y cada generacion consume una peticion de la cuota.
         *
         * <p>SimpleAPI arma la representacion impresa desde el <b>sobre</b> de
         * envio (caratula + set de DTE), no desde el DTE suelto. Los documentos
         * emitidos antes de guardar el sobre no pueden regenerarlo sin volver a
         * enviarlo a SimpleAPI, asi que se responde con un error explicable en vez
         * de mandar el XML equivocado.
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
            if (documento.getXmlSobre() == null || documento.getXmlSobre().length == 0) {
                throw ApiException.conflicto(
                        "Este documento se emitio antes de guardar el sobre de envio, "
                                + "asi que su PDF no se puede regenerar. "
                                + "Consulte el estado ante el SII o emita la boleta de nuevo.");
            }

            byte[] pdf = clienteSimpleApi.obtenerPdf(documento.getXmlSobre());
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

        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        String rutEmisor = optica.getRutEmpresa();
        byte[] certificado = servicioCertificados.archivoDescifrado(opticaId);
        String clave = servicioCertificados.claveDescifrada(opticaId);
        ClienteSimpleApi.EstadoEnvio estado = clienteSimpleApi
                .consultarEstado(rutEmisor, documento.getReceptorRut(), documento.getFolio(),
                        documento.getTotalClp(), documento.getEmitidoEn().toLocalDate().toString(),
                        documento.getTipoDte(), certificado, rutEmisor, clave);
        documento.setRespuestaSii(estado.detalle());
        documento.setActualizadoEn(LocalDateTime.now());

        switch (estado.estado().toUpperCase()) {
            case "DOK" -> documento.setEstado("ACEPTADO");
            // EPR es "en proceso": el SII todavia no resolvio. Se deja en
            // ENVIADO para que la consulta de estado lo vuelva a revisar.
            case "EPR" -> documento.setEstado("ENVIADO");
            case "RCT", "RFR", "FAN", "FAU" -> documento.setEstado("RECHAZADO");
            default -> {
                // Sigue pendiente: el SII puede demorar en responder.
            }
        }
        documentoRepositorio.save(documento);
        return DocumentoDto.de(documento, null);
    }
}
