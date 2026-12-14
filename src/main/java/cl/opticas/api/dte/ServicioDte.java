package cl.opticas.api.dte;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.comun.MedioPago;
import cl.opticas.api.dte.dto.DocumentoDto;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenItem;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.Pago;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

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

    /**
     * Documentos por pasada de sincronizacion. SimpleAPI limita a 3 consultas
     * por segundo y 40 por minuto: un lote mas grande agotaria la cuota y
     * haria fallar las consultas siguientes.
     */
    static final int MAXIMO_POR_SINCRONIZACION = 20;

    /**
     * Tope de documentos por exportacion. Un ano de boletas de una optica
     * pequena no llega a esta cifra; el tope evita cargar un historico
     * completo en memoria si alguien exporta sin filtros.
     */
    static final int MAXIMO_EXPORTACION = 5000;

    /** Total de la venta de ejemplo en la vista previa del ticket. */
    private static final long TOTAL_MUESTRA = 99900L;

    /** RUT generico que el SII acepta para boletas a consumidor final. */
    public static final String RUT_CONSUMIDOR_FINAL = "66666666-6";
    public static final String NOMBRE_CONSUMIDOR_FINAL = "Consumidor final";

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

        // Venta a consumidor final (sin cliente registrado): la boleta se emite
        // con el RUT generico que el SII acepta para boletas sin identificar al
        // comprador.
        Cliente cliente = orden.getClienteId() == null
                ? null
                : clienteRepositorio.findByIdAndOpticaId(orden.getClienteId(), opticaId)
                        .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado"));
        if (cliente != null && (cliente.getRut() == null || cliente.getRut().isBlank())) {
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
        documento.setReceptorRut(cliente == null ? RUT_CONSUMIDOR_FINAL : cliente.getRut());
        documento.setReceptorNombre(cliente == null ? NOMBRE_CONSUMIDOR_FINAL : cliente.getNombreCompleto());
        documento.setEmitidoEn(LocalDateTime.now());
        documento.setActualizadoEn(LocalDateTime.now());

        byte[] certificado = servicioCertificados.archivoDescifrado(opticaId);
        String clave = servicioCertificados.claveDescifrada(opticaId);
        byte[] caf = servicioFolios.cafVigente(opticaId, DocumentoTributario.BOLETA_ELECTRONICA);

        // Paso 1: SimpleAPI timbra y firma el DTE.
        String jsonDte = construirJsonDte(optica, datos, documento, cliente, clave);
        String xmlDte = clienteSimpleApi.generarDte(jsonDte, certificado, caf);
        documento.setXmlDte(ClienteSimpleApi.codificar(xmlDte));

        // Paso 2: se arma el sobre EnvioBOLETA.
        String jsonSobre = construirJsonSobre(optica, datos, clave);
        String sobre = clienteSimpleApi.generarSobre(jsonSobre, certificado,
                ClienteSimpleApi.codificar(xmlDte));
        // Se guarda: SimpleAPI arma el PDF desde el sobre, no desde el DTE.
        documento.setXmlSobre(ClienteSimpleApi.codificar(sobre));

        // Paso 3: se envia al SII.
        String trackId = clienteSimpleApi.enviarAlSii(certificado, optica.getRutEmpresa(),
                clave, ClienteSimpleApi.codificar(sobre));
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
        json.append("\"ComunaOrigen\":\"").append(escaparJson(datos.getComuna())).append("\"");
        // El SII exige el codigo de actividad economica del emisor. Sin el, el
        // documento se rechaza por datos del emisor incompletos.
        if (datos.getActeco() != null && datos.getActeco() > 0) {
            json.append(",\"Acteco\":").append(datos.getActeco());
        }
        if (datos.getCodigoSucursal() != null) {
            json.append(",\"Sucursal\":").append(datos.getCodigoSucursal());
        }
        json.append("},");
        json.append("\"Receptor\":{");
        json.append("\"Rut\":\"").append(escaparJson(documento.getReceptorRut())).append("\",");
        json.append("\"RazonSocial\":\"").append(escaparJson(documento.getReceptorNombre()))
                .append("\"");
        if (cliente != null && cliente.getTelefonoWhatsapp() != null
                && !cliente.getTelefonoWhatsapp().isBlank()) {
            json.append(",\"Contacto\":\"").append(escaparJson(cliente.getTelefonoWhatsapp()))
                    .append("\"");
        }
        json.append("},");
        json.append("\"Totales\":{");
        json.append("\"MontoNeto\":").append(documento.getNetoClp()).append(",");
        json.append("\"IVA\":").append(documento.getIvaClp()).append(",");
        json.append("\"MontoTotal\":").append(documento.getTotalClp()).append("}");
        json.append("},");
        json.append("\"Detalles\":[").append(detallesDte(documento)).append("]},");
        json.append("\"Certificado\":{");
        json.append("\"Rut\":\"").append(escaparJson(optica.getRutEmpresa())).append("\",");
        json.append("\"Password\":\"").append(escaparJson(clavePfx)).append("\"}}");
        return json.toString();
    }

    /**
     * Detalles del DTE.
     *
     * <p>El SII exige que la suma de {@code MontoItem} cuadre con
     * {@code MontoNeto} y que {@code Precio} sea el valor <b>neto</b> unitario.
     * Se enviaba el total con IVA en ambos campos, asi que el SII recibia un
     * documento cuyos totales no cuadraban con las lineas: rechazo por
     * consistencia.
     *
     * <p>Una boleta sin detalle tambien se rechaza, porque el receptor tiene
     * derecho a saber que compro. Se envian los items reales de la orden. El
     * neto se reparte proporcionalmente, y la ultima linea absorbe el redondeo
     * para que la suma sea exacta.
     */
    private String detallesDte(DocumentoTributario documento) {
        List<OrdenItem> items = documento.getOrdenId() == null
                ? List.of()
                : ordenRepositorio.findById(documento.getOrdenId())
                        .map(Orden::getItems).orElse(List.of());

        StringBuilder json = new StringBuilder();
        if (items.isEmpty()) {
            json.append(detalle("Servicios opticos",
                    "Orden N\u00b0 " + documento.getOrdenId(), 1,
                    documento.getNetoClp()));
            return json.toString();
        }

        long totalClp = items.stream().mapToLong(OrdenItem::subtotal).sum();
        long netoAsignado = 0;
        for (int i = 0; i < items.size(); i++) {
            OrdenItem item = items.get(i);
            // El neto del DTE se reparte segun el peso de cada linea en el total
            // de la orden. La ultima linea toma lo que falte, para que la suma
            // de los detalles sea exactamente el neto del encabezado.
            long neto = i == items.size() - 1
                    ? documento.getNetoClp() - netoAsignado
                    : Math.round((double) item.subtotal() / totalClp * documento.getNetoClp());
            netoAsignado += neto;

            if (i > 0) {
                json.append(',');
            }
            json.append(detalle(item.getDescripcion(), "Venta de articulos opticos",
                    item.getCantidad(), neto));
        }
        return json.toString();
    }

    /**
     * Una linea de detalle.
     *
     * <p>{@code Precio} es el neto unitario y {@code MontoItem} el neto de la
     * linea: los dos sin IVA, que es como el SII los espera.
     */
    private String detalle(String nombre, String descripcion, int cantidad, long netoLinea) {
        double precio = cantidad <= 1 ? netoLinea : (double) netoLinea / cantidad;
        return "{\"IndicadorExento\":0,"
                + "\"Nombre\":\"" + escaparJson(recortar(nombre, 80)) + "\","
                + "\"Descripcion\":\"" + escaparJson(recortar(descripcion, 1000)) + "\","
                + "\"Cantidad\":" + cantidad + ".0,"
                + "\"UnidadMedida\":\"un\","
                + "\"Precio\":" + String.format(Locale.ROOT, "%.2f", precio) + ","
                + "\"Descuento\":0,"
                + "\"Recargo\":0,"
                + "\"MontoItem\":" + netoLinea + "}";
    }

    /** El SII rechaza un detalle con el nombre o la descripcion desmedidos. */
    private static String recortar(String texto, int maximo) {
        String limpio = texto == null ? "" : texto.trim();
        return limpio.length() <= maximo ? limpio : limpio.substring(0, maximo);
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

        // Sin un CAF del tipo 61 la nota no se puede timbrar. Se avisa antes de
        // reservar el folio, con la instruccion concreta en vez de un error
        // generico de "no hay CAF".
        if (servicioFolios.disponibles(opticaId, DocumentoTributario.NOTA_CREDITO) <= 0) {
            throw ApiException.conflicto(
                    "No hay folios de nota de credito (tipo 61). Descargue un CAF de ese "
                            + "tipo en Ajustes antes de anular.");
        }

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
        nota.setXmlDte(ClienteSimpleApi.codificar(xmlDte));

        String jsonSobre = construirJsonSobre(optica, datos, clave);
        String sobre = clienteSimpleApi.generarSobre(jsonSobre, certificado,
                ClienteSimpleApi.codificar(xmlDte));
        nota.setXmlSobre(ClienteSimpleApi.codificar(sobre));

        String trackId = clienteSimpleApi.enviarAlSii(certificado, optica.getRutEmpresa(),
                clave, ClienteSimpleApi.codificar(sobre));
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
        json.append("\"ComunaOrigen\":\"").append(escaparJson(datos.getComuna())).append("\"");
        if (datos.getActeco() != null && datos.getActeco() > 0) {
            json.append(",\"Acteco\":").append(datos.getActeco());
        }
        if (datos.getCodigoSucursal() != null) {
            json.append(",\"Sucursal\":").append(datos.getCodigoSucursal());
                    }
                    json.append("},");
        json.append("\"Receptor\":{");
        json.append("\"Rut\":\"").append(escaparJson(nota.getReceptorRut())).append("\",");
        json.append("\"RazonSocial\":\"").append(escaparJson(nota.getReceptorNombre()))
                .append("\"},");
        json.append("\"Totales\":{");
        json.append("\"MontoNeto\":").append(nota.getNetoClp()).append(",");
        json.append("\"IVA\":").append(nota.getIvaClp()).append(",");
        json.append("\"MontoTotal\":").append(nota.getTotalClp()).append("}");
        json.append("},");
                    // El detalle de la nota va a neto, igual que en la boleta: el SII
                    // cuadra MontoItem contra MontoNeto.
                    json.append("\"Detalles\":[")
                            .append(detalle("Anulacion boleta",
                                    "Anula boleta folio " + original.getFolio(), 1, nota.getNetoClp()))
                            .append("],");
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
     * Reintenta la emision de una boleta rechazada.
     *
     * <p>Una boleta rechazada por el SII no se puede reenviar: el folio ya
     * quedo marcado como usado en el CAF. El reintento emite un documento
     * nuevo con el siguiente folio disponible, reutilizando la orden y sus
     * datos congelados. La boleta rechazada se conserva como historial.
     *
     * <p>No se reintenta si el rechazo fue por datos del emisor o del CAF:
     * volver a emitir con la misma configuracion fallaria igual y solo
     * gastaria otro folio. En ese caso el mensaje pide corregir primero.
     */
    @Transactional
    public DocumentoDto reintentar(Long opticaId, Long documentoId) {
        servicioTributario.exigirPuedeEmitir(opticaId);

        DocumentoTributario rechazado = documentoRepositorio
                .findByIdAndOpticaId(documentoId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Documento no encontrado"));

        if (!"RECHAZADO".equals(rechazado.getEstado())) {
            throw ApiException.conflicto(
                    "Solo se puede reintentar una boleta rechazada. Estado actual: "
                            + rechazado.getEstado());
        }
        if (rechazado.getTipoDte() != DocumentoTributario.BOLETA_ELECTRONICA) {
            throw ApiException.conflicto("Solo se pueden reintentar boletas electronicas");
        }
        if (rechazado.getOrdenId() == null) {
            throw ApiException.conflicto(
                    "La boleta rechazada no tiene una orden asociada para reintentar");
        }

        // Si el rechazo fue por configuracion, reintentar gasta otro folio para
        // obtener el mismo error. Se corta antes de reservar.
        String detalle = rechazado.getRespuestaSii() == null
                ? "" : rechazado.getRespuestaSii().toUpperCase();
        if (detalle.contains("EMP") || detalle.contains("FIRMA")
                || detalle.contains("CAF") || detalle.contains("CERTIFICADO")) {
            throw ApiException.conflicto(
                    "El rechazo fue por la configuracion tributaria o el CAF. Corrija "
                            + "el problema en Ajustes antes de reintentar: "
                            + rechazado.getRespuestaSii());
        }

        return emitir(opticaId, rechazado.getOrdenId());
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
        Cliente cliente = orden.getClienteId() == null
                ? null
                : clienteRepositorio.findByIdAndOpticaId(orden.getClienteId(), opticaId)
                        .orElse(null);
        List<Pago> pagos = pagoRepositorio
                .findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(ordenId);

        DocumentoTributario documento = null;
        ServicioTimbre.Codigo timbre = null;
        if (documentoId != null) {
            documento = documentoRepositorio.findByIdAndOpticaId(documentoId, opticaId)
                    .orElseThrow(() -> ApiException.noEncontrado("Documento no encontrado"));
            // El documento tiene que ser de esta orden: si no, el ticket de una
            // venta saldria con el folio y el timbre de otra.
            if (documento.getOrdenId() == null
                    || !documento.getOrdenId().equals(orden.getId())) {
                throw ApiException.solicitudInvalida(
                        "El documento no corresponde a la orden indicada");
            }
            if (documento.getXmlDte() != null && documento.getXmlDte().length > 0) {
                timbre = servicioTimbre.codigo(documento.getXmlDte());
            }
        }
        return servicioTicketImagen.generar(optica, orden, cliente, pagos, documento, timbre);
    }

    /**
         * Vista previa del ticket para la pantalla de Ajustes.
         *
         * <p>Se arma con datos de ejemplo y no con una venta real: el usuario esta
         * configurando el emisor y necesita ver como queda la boleta sin cobrar
         * nada ni consumir folios del SII. El timbre es de muestra, generado desde
         * un TED sintetico de un largo tipico.
         *
         * @param conTimbre {@code true} para la boleta electronica, {@code false}
         *                  para el comprobante no fiscal
         */
        @Transactional(readOnly = true)
        public byte[] vistaPreviaTicket(Long opticaId, boolean conTimbre) {
            Optica optica = opticaRepositorio.findById(opticaId)
                    .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
            DatosTributarios datos = servicioTributario.datosDe(opticaId);

            Orden orden = ordenDeMuestra();
            String nombreEmisor = datos != null && datos.getRazonSocial() != null
                    ? datos.getRazonSocial() : optica.getRazonSocial();
            Optica emisor = new Optica();
            emisor.setNombre(optica.getNombre());
            emisor.setRutEmpresa(optica.getRutEmpresa());
            emisor.setRazonSocial(nombreEmisor);
            emisor.setGiro(datos != null ? datos.getGiroSii() : optica.getGiro());
            emisor.setDireccion(datos != null ? datos.getDireccion() : optica.getDireccion());
            emisor.setComuna(datos != null ? datos.getComuna() : optica.getComuna());
            emisor.setTelefono(optica.getTelefono());
            emisor.setPieDocumento(optica.getPieDocumento());

            Cliente cliente = new Cliente();
            cliente.setNombreCompleto("Cliente de Ejemplo");
            cliente.setRut("12345678-5");

            DocumentoTributario documento = null;
            ServicioTimbre.Codigo timbre = null;
            if (conTimbre) {
                documento = documentoDeMuestra(orden, cliente);
                timbre = servicioTimbre.codigoDesdeTed(tedDeMuestra());
            }
            return servicioTicketImagen.generarVistaPrevia(emisor, orden, cliente,
                    pagosDeMuestra(), documento, timbre);
        }

        /** Venta de ejemplo, con el desglose de IVA que exige el SII. */
        private static Orden ordenDeMuestra() {
            Orden orden = new Orden();
            orden.setNumeroOrden(1L);
            orden.setCreadoEn(LocalDateTime.now());

            OrdenItem armazon = new OrdenItem();
            armazon.setDescripcion("Armazon oftalmico");
            armazon.setCantidad(1);
            armazon.setPrecioUnitarioClp(49900);

            OrdenItem cristales = new OrdenItem();
            cristales.setDescripcion("Cristales monofocales antirreflejo");
            cristales.setCantidad(1);
            cristales.setPrecioUnitarioClp(50000);

            orden.setItems(List.of(armazon, cristales));
            orden.setSubtotalClp(TOTAL_MUESTRA);
            orden.setDescuentoClp(0);
            orden.setTotalClp(TOTAL_MUESTRA);
            return orden;
        }

        /** Abonos de ejemplo: uno solo, con el total de la venta. */
        private static List<Pago> pagosDeMuestra() {
            Pago pago = new Pago();
            pago.setMedioPago(MedioPago.TARJETA);
            pago.setMontoClp(TOTAL_MUESTRA);
            return List.of(pago);
        }

        private static DocumentoTributario documentoDeMuestra(Orden orden, Cliente cliente) {
            long total = orden.getTotalClp();
            long neto = Math.round(total / (1 + TASA_IVA));
            DocumentoTributario documento = new DocumentoTributario();
            documento.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
            documento.setFolio(1234L);
            documento.setEstado("ACEPTADO");
            documento.setNetoClp(neto);
            documento.setIvaClp(total - neto);
            documento.setTotalClp(total);
            documento.setReceptorRut(cliente.getRut());
            documento.setReceptorNombre(cliente.getNombreCompleto());
            return documento;
        }

        /**
         * TED de muestra, del largo de una boleta real.
         *
         * <p>No se puede inventar un TED corto: el timbre mide lo que mide su
         * contenido, y la vista previa tiene que mostrar el tamaÃ±o real que va a
         * ocupar en el papel. La firma FRMT de un TED real ocupa unos 344
         * caracteres (una firma RSA de 2048 bits en base64).
         */
        private static String tedDeMuestra() {
            StringBuilder ted = new StringBuilder("<TED version=\"1.0\">");
            ted.append("<DD><RE>76543210-3</RE><TD>39</TD><F>1234</F><FE>")
                    .append(LocalDate.now())
                    .append("</FE><RR>12345678-5</RR><RSR>Cliente de Ejemplo</RSR>")
                    .append("<MNT>").append(TOTAL_MUESTRA).append("</MNT>")
                    .append("<IT1>Armazon oftalmico y cristales monofocales</IT1>")
                    .append("<CAF version=\"1.0\"><DA><RE>76543210-3</RE>")
                    .append("<RS>Optica Vision Clara</RS><TD>39</TD>")
                    .append("<RNG><D>1</D><H>500</H></RNG><FA>2020-01-01</FA>")
                    .append("<RSAPK><M>1a2b3c4d5e6f7g8h9i0j</M><E>AQAB</E></RSAPK>")
                    .append("<IDK>100</IDK></DA><FRMA>")
                    .append("YWJjZGVmZ2hpamtsbW5vcHFyc3R1dnd4eXo=")
                    .append("</FRMA></CAF><TSTED>").append(LocalDateTime.now())
                    .append("</TSTED></DD>");
            // La firma RSA 2048 en base64 son 344 caracteres. Es la parte mas grande
            // del TED y la que define el largo total del codigo.
            ted.append("<FRMT algoritmo=\"SHA1withRSA\">");
            ted.append("T".repeat(344));
            ted.append("</FRMT></TED>");
            return ted.toString();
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
        return listar(opticaId, pagina, tamano, null, null);
    }

    /**
     * Listado paginado con filtros opcionales de estado y tipo de documento.
     * Los filtros vacios se ignoran, de modo que el listado sin filtros sigue
     * siendo el historico completo.
     */
    @Transactional(readOnly = true)
    public PaginaDocumentos listar(Long opticaId, int pagina, int tamano,
                                   String estado, Integer tipoDte) {
        int tam = Math.min(Math.max(tamano, 1), 100);
        Pageable paginacion = PageRequest.of(Math.max(pagina, 0), tam,
                Sort.by(Sort.Direction.DESC, "emitidoEn"));

        String estadoFiltro = (estado == null || estado.isBlank()) ? null : estado.trim();
        Page<DocumentoTributario> resultado;
        if (estadoFiltro != null && tipoDte != null) {
            resultado = documentoRepositorio
                    .findByOpticaIdAndEstadoAndTipoDteOrderByEmitidoEnDesc(
                            opticaId, estadoFiltro, tipoDte, paginacion);
        } else if (estadoFiltro != null) {
            resultado = documentoRepositorio.findByOpticaIdAndEstadoOrderByEmitidoEnDesc(
                    opticaId, estadoFiltro, paginacion);
        } else if (tipoDte != null) {
            resultado = documentoRepositorio.findByOpticaIdAndTipoDteOrderByEmitidoEnDesc(
                    opticaId, tipoDte, paginacion);
        } else {
            resultado = documentoRepositorio
                    .findByOpticaIdOrderByEmitidoEnDesc(opticaId, paginacion);
        }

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

    /**
     * Documentos de la optica para exportar, con los mismos filtros del listado
     * pero sin paginar. Se acota a un maximo para no cargar un historico
     * completo en memoria.
     */
    @Transactional(readOnly = true)
    public List<DocumentoTributario> paraExportar(Long opticaId, String estado,
                                                  Integer tipoDte) {
        String estadoFiltro = (estado == null || estado.isBlank()) ? null : estado.trim();
        Pageable tope = PageRequest.of(0, MAXIMO_EXPORTACION,
                Sort.by(Sort.Direction.DESC, "emitidoEn"));
        if (estadoFiltro != null && tipoDte != null) {
            return documentoRepositorio.findByOpticaIdAndEstadoAndTipoDteOrderByEmitidoEnDesc(
                    opticaId, estadoFiltro, tipoDte, tope).getContent();
        }
        if (estadoFiltro != null) {
            return documentoRepositorio.findByOpticaIdAndEstadoOrderByEmitidoEnDesc(
                    opticaId, estadoFiltro, tope).getContent();
        }
        if (tipoDte != null) {
            return documentoRepositorio.findByOpticaIdAndTipoDteOrderByEmitidoEnDesc(
                    opticaId, tipoDte, tope).getContent();
        }
        return documentoRepositorio.findByOpticaIdOrderByEmitidoEnDesc(opticaId, tope)
                .getContent();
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
         * <p>SimpleAPI arma la representacion impresa desde el <b>DTE</b> timbrado
         * y firmado, no desde el sobre de envio. Los documentos emitidos antes de
         * guardar el DTE no pueden regenerarlo sin volver a timbrar, asi que se
         * responde con un error explicable en vez de mandar el XML equivocado.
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
            if (documento.getXmlDte() == null || documento.getXmlDte().length == 0) {
                throw ApiException.conflicto(
                        "Este documento no tiene el DTE guardado, asi que su PDF no se "
                                + "puede generar. Emita la boleta de nuevo.");
            }

            byte[] pdf = clienteSimpleApi.obtenerPdf(documento.getXmlDte(),
                    documento.getEmitidoEn().toLocalDate());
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
        consultarYGuardar(documento);
        return DocumentoDto.de(documento, null);
    }

    /**
     * Sincroniza los documentos que quedaron en vuelo.
     *
     * <p>Una boleta enviada al SII no queda aceptada en el acto: el SII
     * responde despues, a veces en segundos y a veces en minutos. Sin este
     * proceso el documento se queda en ENVIADO para siempre, y una boleta sin
     * veredicto no es un documento tributario valido: si el SII la rechazo y
     * nadie consulto, la venta queda sin respaldo.
     *
     * <p>Se procesan en lotes chicos porque SimpleAPI limita a 3 consultas por
     * segundo y 40 por minuto. Un fallo en un documento no detiene el resto.
     *
     * @param opticaId si viene, solo sincroniza esa optica
     * @return cuantos documentos se consultaron
     */
    @Transactional
    public int sincronizarPendientes(Long opticaId) {
        List<DocumentoTributario> pendientes = opticaId == null
                ? documentoRepositorio.findByEstadoAndTrackIdIsNotNullOrderByIdAsc("ENVIADO")
                : documentoRepositorio
                        .findByOpticaIdAndEstadoAndTrackIdIsNotNullOrderByIdAsc(
                                opticaId, "ENVIADO");

        int consultados = 0;
        for (DocumentoTributario documento : pendientes) {
            if (consultados >= MAXIMO_POR_SINCRONIZACION) {
                break;
            }
            try {
                consultarYGuardar(documento);
                consultados++;
            } catch (RuntimeException ex) {
                // Un documento que falla no debe frenar al resto: se reintenta
                // en la proxima pasada.
                registro.warn("No se pudo sincronizar el documento {}: {}",
                        documento.getId(), ex.getMessage());
            }
        }
        return consultados;
    }

    /**
     * Consulta el veredicto del SII para un documento y lo persiste.
     *
     * <p>Los estados transitorios (EPR, FAN, FAU, FNA) dejan el documento en
     * ENVIADO a proposito: el SII todavia no resolvio y hay que volver a
     * preguntar. Marcarlos RECHAZADO daba por perdida una boleta que solo
     * estaba en cola.
     */
    private void consultarYGuardar(DocumentoTributario documento) {
        Long opticaId = documento.getOpticaId();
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
            // EPR es "envio procesado": el SII ya reviso el sobre y falta el
            // veredicto del documento, o simplemente aun no resolvio. Se deja
            // en ENVIADO para que la consulta lo vuelva a revisar.
            case "EPR" -> documento.setEstado("ENVIADO");
            // Rechazos definitivos del documento.
            case "RCT", "RFR", "RCO", "RCH" -> documento.setEstado("RECHAZADO");
            // FAN y FAU son transitorios: el SII no encontro el envio todavia.
            // Marcarlos RECHAZADO daba por perdida una boleta que solo estaba
            // en cola, y ademas impedia volver a consultarla.
            case "FAN", "FAU", "FNA" -> documento.setEstado("ENVIADO");
            // Empresa no autorizada a emitir boletas, o no habilitada.
            case "EMP" -> documento.setEstado("RECHAZADO");
            default -> {
                // Sigue pendiente: el SII puede demorar en responder.
            }
        }
        documentoRepositorio.save(documento);
    }
}
