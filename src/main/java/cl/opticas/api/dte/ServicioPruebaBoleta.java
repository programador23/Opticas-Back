package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.dte.dto.EstadoTributarioDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Boleta de prueba previa a habilitar la emision real.
 *
 * <p>Activar el interruptor solo declara la intencion de usar boletas. Antes
 * de emitir en produccion la optica debe comprobar que su certificado, sus
 * folios y sus datos tributarios producen un DTE que el SII acepta. Sin esta
 * prueba se consumirian folios reales que el SII rechazaria.
 *
 * <p>La prueba usa un folio real del CAF cargado: es la unica forma de saber
 * si el SII acepta la configuracion. El folio queda registrado en
 * {@code prueba_folio} para trazabilidad.
 */
@Service
public class ServicioPruebaBoleta {

    /** RUT de receptor generico para la boleta de prueba. */
    private static final String RUT_PRUEBA = "66666666-6";
    private static final String NOMBRE_PRUEBA = "Contribuyente de prueba";
    private static final long MONTO_PRUEBA = 1000L;
    private static final double TASA_IVA = 0.19;

    private final DatosTributariosRepositorio datosRepositorio;
    private final OpticaRepositorio opticaRepositorio;
    private final ServicioCertificados servicioCertificados;
    private final ServicioFolios servicioFolios;
    private final ServicioTributario servicioTributario;
    private final ClienteSimpleApi clienteSimpleApi;
    private final DocumentoTributarioRepositorio documentoRepositorio;

    public ServicioPruebaBoleta(DatosTributariosRepositorio datosRepositorio,
                                OpticaRepositorio opticaRepositorio,
                                ServicioCertificados servicioCertificados,
                                ServicioFolios servicioFolios,
                                ServicioTributario servicioTributario,
                                ClienteSimpleApi clienteSimpleApi,
                                DocumentoTributarioRepositorio documentoRepositorio) {
        this.datosRepositorio = datosRepositorio;
        this.opticaRepositorio = opticaRepositorio;
        this.servicioCertificados = servicioCertificados;
        this.servicioFolios = servicioFolios;
        this.servicioTributario = servicioTributario;
        this.clienteSimpleApi = clienteSimpleApi;
        this.documentoRepositorio = documentoRepositorio;
    }

    /**
     * Emite una boleta de prueba y guarda el resultado. Si el SII la acepta,
     * la optica queda verificada y puede emitir boletas reales.
     */
    @Transactional
    public EstadoTributarioDto ejecutar(Long opticaId) {
        DatosTributarios datos = datosRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.solicitudInvalida(
                        "Configure los datos tributarios antes de probar la emision"));

        if (!datos.isBoletasHabilitadas()) {
            throw ApiException.conflicto(
                    "Active el interruptor de boletas antes de ejecutar la prueba");
        }
        if (!servicioCertificados.existe(opticaId)) {
            throw ApiException.conflicto(
                    "Cargue el certificado digital antes de ejecutar la prueba");
        }
        if (servicioFolios.disponibles(opticaId, DocumentoTributario.BOLETA_ELECTRONICA) <= 0) {
            throw ApiException.conflicto(
                    "Descargue folios del SII antes de ejecutar la prueba");
        }

        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));

        long folio = servicioFolios.reservarSiguiente(
                opticaId, DocumentoTributario.BOLETA_ELECTRONICA);

        long neto = Math.round(MONTO_PRUEBA / (1 + TASA_IVA));
        long iva = MONTO_PRUEBA - neto;

        DocumentoTributario prueba = new DocumentoTributario();
        prueba.setOpticaId(opticaId);
        prueba.setOrdenId(null);
        prueba.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        prueba.setFolio(folio);
        prueba.setEstado("PENDIENTE");
        prueba.setNetoClp(neto);
        prueba.setIvaClp(iva);
        prueba.setTotalClp(MONTO_PRUEBA);
        prueba.setReceptorRut(RUT_PRUEBA);
        prueba.setReceptorNombre(NOMBRE_PRUEBA);
        prueba.setEmitidoEn(LocalDateTime.now());
        prueba.setActualizadoEn(LocalDateTime.now());

        datos.setPruebaFolio(folio);
        datos.setPruebaEstado("PENDIENTE");
        datos.setPruebaMensaje(null);

        try {
            byte[] certificado = servicioCertificados.archivoDescifrado(opticaId);
            String clave = servicioCertificados.claveDescifrada(opticaId);
            byte[] caf = servicioFolios.cafVigente(opticaId,
                    DocumentoTributario.BOLETA_ELECTRONICA);

            String jsonDte = construirJsonPrueba(optica, datos, prueba, clave);
            String xmlDte = clienteSimpleApi.generarDte(jsonDte, certificado, caf);

            String jsonSobre = construirJsonSobre(optica, datos, clave);
            String sobre = clienteSimpleApi.generarSobre(jsonSobre, certificado,
                    ClienteSimpleApi.codificar(xmlDte));

            String trackId = clienteSimpleApi.enviarAlSii(certificado,
                    optica.getRutEmpresa(), clave,
                    ClienteSimpleApi.codificar(sobre));

            // Un track id solo dice que el SII recibio el sobre, no que acepto
            // el documento. Se consulta el estado hasta obtener un veredicto:
            // marcar la optica como verificada con el puro track id habilitaba
            // la emision real aunque el SII hubiera rechazado la prueba.
            prueba.setTrackId(trackId);
            String veredicto = esperarVeredicto(optica, prueba, certificado, clave);
            datos.setPruebaFolio(folio);

            if ("DOK".equals(veredicto)) {
                prueba.setEstado("ACEPTADO");
                datos.setPruebaEstado("ACEPTADO");
                datos.setPruebaMensaje("El SII acepto la boleta de prueba. Track " + trackId);
                datos.setBoletasVerificadas(true);
                datos.setVerificadoEn(LocalDateTime.now());
            } else {
                prueba.setEstado("RECHAZADO");
                datos.setPruebaEstado("RECHAZADO");
                datos.setPruebaMensaje("El SII no acepto la prueba (estado " + veredicto
                        + "). Track " + trackId);
                datos.setBoletasVerificadas(false);
                datos.setVerificadoEn(null);
            }
            documentoRepositorio.save(prueba);
        } catch (RuntimeException ex) {
            // La prueba fallo: se deja constancia y la optica sigue sin poder
            // emitir. El folio consumido no se recupera, pero queda registrado.
            datos.setPruebaEstado("RECHAZADO");
            datos.setPruebaMensaje(recortar(ex.getMessage()));
            datos.setBoletasVerificadas(false);
            datos.setVerificadoEn(null);
        }

        datos.setActualizadaEn(LocalDateTime.now());
        datosRepositorio.save(datos);
        return servicioTributario.estado(opticaId);
    }

    /**
     * JSON del DTE de prueba: mismo formato que la emision real.
     *
     * <p>Los montos del detalle van a neto, igual que en
     * {@link ServicioDte}: el SII cuadra {@code MontoItem} contra
     * {@code MontoNeto}. Enviar el total con IVA hacia que rechazara la prueba
     * por inconsistencia de totales.
     */
    private String construirJsonPrueba(Optica optica, DatosTributarios datos,
                                       DocumentoTributario documento, String clavePfx) {
        StringBuilder json = new StringBuilder();
        json.append("{\"Documento\":{");
        json.append("\"Encabezado\":{");
        json.append("\"IdentificacionDTE\":{");
        json.append("\"TipoDTE\":").append(documento.getTipoDte()).append(",");
        json.append("\"Folio\":").append(documento.getFolio()).append(",");
        json.append("\"FechaEmision\":\"").append(documento.getEmitidoEn().toLocalDate())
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
        json.append("\"Rut\":\"").append(escaparJson(documento.getReceptorRut())).append("\",");
        json.append("\"RazonSocial\":\"").append(escaparJson(documento.getReceptorNombre()))
                .append("\"},");
        json.append("\"Totales\":{");
        json.append("\"MontoNeto\":").append(documento.getNetoClp()).append(",");
        json.append("\"IVA\":").append(documento.getIvaClp()).append(",");
        json.append("\"MontoTotal\":").append(documento.getTotalClp()).append("}");
        json.append("},");
        json.append("\"Detalles\":[{");
        json.append("\"IndicadorExento\":0,");
        json.append("\"Nombre\":\"").append(escaparJson("Prueba de emision")).append("\",");
        json.append("\"Descripcion\":\"").append(escaparJson("Boleta de prueba")).append("\",");
        json.append("\"Cantidad\":1.0,");
        json.append("\"UnidadMedida\":\"un\",");
        json.append("\"Precio\":").append(documento.getNetoClp()).append(".0,");
        json.append("\"Descuento\":0,");
        json.append("\"Recargo\":0,");
        json.append("\"MontoItem\":").append(documento.getNetoClp());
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
                // El SII solo recibe envios de boleta a este RUT fijo.
                + "\"RutReceptor\":\"60803000-K\","
                + "\"FechaResolucion\":\"" + LocalDate.now() + "\","
                + "\"NumeroResolucion\":0}}";
    }

    /**
     * Consulta el estado del envio hasta obtener un veredicto del SII.
     *
     * <p>La consulta es asincrona: justo despues del envio el SII suele
     * responder EPR ("en proceso"). Se reintenta unas pocas veces con espera
     * creciente; si sigue sin veredicto se devuelve el ultimo estado y la optica
     * queda sin verificar, que es el resultado seguro.
     *
     * @return DOK si el SII acepto, o el ultimo estado conocido
     */
    private String esperarVeredicto(Optica optica, DocumentoTributario prueba,
                                    byte[] certificado, String clave) {
        String ultimo = "EPR";
        // El SII resuelve una boleta en segundos, pero no siempre en el primer
        // intento. Tres consultas cubren la demora normal sin colgar la
        // peticion del usuario mas de lo razonable.
        int[] esperas = {0, 2000, 4000};
        for (int intento = 0; intento < esperas.length; intento++) {
            if (esperas[intento] > 0) {
                try {
                    Thread.sleep(esperas[intento]);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return ultimo;
                }
            }
            ClienteSimpleApi.EstadoEnvio estado = clienteSimpleApi.consultarEstado(
                    optica.getRutEmpresa(), prueba.getReceptorRut(), prueba.getFolio(),
                    prueba.getTotalClp(), prueba.getEmitidoEn().toLocalDate().toString(),
                    prueba.getTipoDte(), certificado, optica.getRutEmpresa(), clave);
            ultimo = estado.estado() == null ? "DESCONOCIDO" : estado.estado().toUpperCase();
            prueba.setRespuestaSii(estado.detalle());
            if (!"EPR".equals(ultimo) && !"DESCONOCIDO".equals(ultimo)) {
                return ultimo;
            }
        }
        return ultimo;
    }

    private static String escaparJson(String valor) {
        if (valor == null) return "";
        return valor.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String recortar(String mensaje) {
        if (mensaje == null) return "La prueba fallo sin detalle";
        return mensaje.length() <= 500 ? mensaje : mensaje.substring(0, 500);
    }
}
