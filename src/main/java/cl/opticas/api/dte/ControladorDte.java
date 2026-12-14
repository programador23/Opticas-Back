package cl.opticas.api.dte;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.dte.dto.DocumentoDto;
import cl.opticas.api.dte.dto.EstadoTributarioDto;
import cl.opticas.api.dte.dto.SolicitudAnulacion;
import cl.opticas.api.dte.dto.SolicitudDatosTributarios;
import cl.opticas.api.dte.dto.SolicitudInterruptoresTributarios;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Configuracion tributaria y emision de boletas.
 *
 * <p>La configuracion la administra el dueno de la optica; la emision la puede
 * hacer tambien el vendedor, porque es parte del cobro en el meson.
 */
@RestController
@RequestMapping("/api")
public class ControladorDte {

    private final ServicioTributario servicioTributario;
    private final ServicioCertificados servicioCertificados;
    private final ServicioFolios servicioFolios;
    private final ServicioDte servicioDte;
    private final ServicioPruebaBoleta servicioPruebaBoleta;
    private final LimitadorSincronizacion limitadorSincronizacion;
    private final ExportadorBoletas exportadorBoletas;
    private final ContextoOptica contextoOptica;

    public ControladorDte(ServicioTributario servicioTributario,
                          ServicioCertificados servicioCertificados,
                          ServicioFolios servicioFolios,
                          ServicioDte servicioDte,
                          ServicioPruebaBoleta servicioPruebaBoleta,
                          LimitadorSincronizacion limitadorSincronizacion,
                          ExportadorBoletas exportadorBoletas,
                          ContextoOptica contextoOptica) {
        this.servicioTributario = servicioTributario;
        this.servicioCertificados = servicioCertificados;
        this.servicioFolios = servicioFolios;
        this.servicioDte = servicioDte;
        this.servicioPruebaBoleta = servicioPruebaBoleta;
        this.limitadorSincronizacion = limitadorSincronizacion;
        this.exportadorBoletas = exportadorBoletas;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping("/mi-optica/tributario")
    public EstadoTributarioDto estado() {
        contextoOptica.exigirAdmin();
        return servicioTributario.estado(contextoOptica.opticaId());
    }

    /**
     * Disponibilidad del modulo de boletas. Lo consulta cualquier usuario de
     * mostrador para saber si debe ofrecer la emision; el detalle tributario
     * completo sigue reservado al administrador.
         *
         * <p>Incluye el interruptor del comprobante no fiscal porque el meson
         * necesita saber con que documento respaldar la venta. Boleta y
         * comprobante conviven: la boleta respalda la venta pagada completa y
         * el comprobante los abonos parciales.
     */
    @GetMapping("/mi-optica/boletas-habilitadas")
    public DisponibilidadBoletas disponibilidad() {
        contextoOptica.exigirMostrador();
        EstadoTributarioDto estado = servicioTributario.estado(contextoOptica.opticaId());
            boolean boletas = estado.datos() != null && estado.datos().boletasHabilitadas();
            boolean comprobante = estado.datos() != null && estado.datos().comprobanteHabilitado();
            return new DisponibilidadBoletas(boletas, comprobante);
    }

        /**
         * @param habilitadas           emite boleta electronica ante el SII
         * @param comprobanteHabilitado imprime comprobante de venta no fiscal
         */
        public record DisponibilidadBoletas(boolean habilitadas, boolean comprobanteHabilitado) {
    }

    @PutMapping("/mi-optica/tributario")
    public EstadoTributarioDto guardar(@Valid @RequestBody SolicitudDatosTributarios solicitud) {
        contextoOptica.exigirAdmin();
        return servicioTributario.guardarDatos(contextoOptica.opticaId(), solicitud);
    }

    /**
     * Cambia solo los interruptores de boletas y comprobante.
     *
     * <p>Va aparte del PUT porque ese exige el formulario tributario completo:
     * una optica que aun no configura el SII no podria apagar el comprobante.
     */
    @PatchMapping("/mi-optica/tributario/interruptores")
    public EstadoTributarioDto actualizarInterruptores(
            @RequestBody SolicitudInterruptoresTributarios solicitud) {
        contextoOptica.exigirAdmin();
        return servicioTributario.actualizarInterruptores(
                contextoOptica.opticaId(),
                solicitud.boletasHabilitadas(),
                solicitud.comprobanteHabilitado());
    }

    @PostMapping("/mi-optica/certificado")
    public EstadoTributarioDto subirCertificado(@RequestParam("archivo") MultipartFile archivo,
                                                @RequestParam("clave") String clave) {
        contextoOptica.exigirAdmin();
        Long opticaId = contextoOptica.opticaId();
        servicioCertificados.guardar(opticaId, archivo, clave);
        return servicioTributario.estado(opticaId);
    }

    @DeleteMapping("/mi-optica/certificado")
    public EstadoTributarioDto quitarCertificado() {
        contextoOptica.exigirAdmin();
        Long opticaId = contextoOptica.opticaId();
        servicioCertificados.eliminar(opticaId);
        return servicioTributario.estado(opticaId);
    }

    /**
     * Descarga un CAF nuevo desde el SII. Requiere el certificado cargado:
     * el SII autentica al emisor con el, no con la API key.
     *
     * <p>El tipo de documento importa: la boleta electronica es 39, pero la
     * nota de credito con la que se anula es 61. Sin un CAF del tipo 61 la
     * anulacion no se puede timbrar, asi que el tipo se recibe por parametro.
     */
    @PostMapping("/mi-optica/folios")
    public EstadoTributarioDto descargarFolios(
            @RequestParam(defaultValue = "100") int cantidad,
            @RequestParam(defaultValue = "39") int tipoDte) {
        contextoOptica.exigirAdmin();
        Long opticaId = contextoOptica.opticaId();
        servicioFolios.descargarDelSii(opticaId, tipoDte, cantidad);
        return servicioTributario.estado(opticaId);
    }

    /**
     * Fuerza la sincronizacion de los documentos en vuelo de la optica.
     *
     * <p>El job programado ya lo hace cada 5 minutos; este endpoint sirve para
     * que el usuario no tenga que esperar cuando acaba de emitir. Se limita a
     * una llamada por minuto y optica: cada consulta consume cuota de SimpleAPI
     * y el boton no debe convertirse en una fuente de peticiones.
     *
     * @return cuantos documentos se consultaron
     */
    @PostMapping("/mi-optica/boletas/sincronizar")
    public Sincronizacion sincronizar() {
        contextoOptica.exigirMostrador();
        Long opticaId = contextoOptica.opticaId();
        limitadorSincronizacion.registrar(opticaId);
        int consultados = servicioDte.sincronizarPendientes(opticaId);
        return new Sincronizacion(consultados,
                limitadorSincronizacion.segundosRestantes(opticaId));
    }

    /**
     * @param consultados documentos cuyo estado se volvio a preguntar al SII
     * @param esperaSegundos segundos hasta poder sincronizar de nuevo
     */
    public record Sincronizacion(int consultados, long esperaSegundos) {
    }

    /**
     * Emite una boleta de prueba. Es el ultimo paso antes de habilitar la
     * emision real: si el SII la acepta, la optica queda verificada.
     */
    @PostMapping("/mi-optica/prueba")
    public EstadoTributarioDto probarEmision() {
        contextoOptica.exigirAdmin();
        return servicioPruebaBoleta.ejecutar(contextoOptica.opticaId());
    }

    /**
     * Emite la boleta de una orden. El vendedor puede hacerlo: es parte del
     * cobro, no una tarea administrativa.
     */
    @PostMapping("/ordenes/{ordenId}/boleta")
    public DocumentoDto emitir(@PathVariable Long ordenId) {
        contextoOptica.exigirMostrador();
        return servicioDte.emitir(contextoOptica.opticaId(), ordenId);
    }

    @GetMapping("/ordenes/{ordenId}/boletas")
    public List<DocumentoDto> deOrden(@PathVariable Long ordenId) {
        contextoOptica.exigirMostrador();
        return servicioDte.deOrden(contextoOptica.opticaId(), ordenId);
    }

    @GetMapping("/documentos")
    public ServicioDte.PaginaDocumentos listar(
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Integer tipoDte) {
        contextoOptica.exigirMostrador();
        return servicioDte.listar(contextoOptica.opticaId(), pagina, tamano, estado, tipoDte);
    }

    @GetMapping("/documentos/{id}")
    public DocumentoDto obtener(@PathVariable Long id) {
        contextoOptica.exigirMostrador();
        return servicioDte.obtener(contextoOptica.opticaId(), id);
    }

    /**
     * Descarga el libro de boletas en CSV para el contador.
     *
     * <p>Respeta los mismos filtros del listado, de modo que se puede exportar
     * solo lo que se esta viendo en pantalla.
     */
    @GetMapping("/documentos/exportar")
    public ResponseEntity<byte[]> exportar(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Integer tipoDte) {
        contextoOptica.exigirAdmin();
        Long opticaId = contextoOptica.opticaId();
        byte[] csv = exportadorBoletas.generar(
                servicioDte.paraExportar(opticaId, estado, tipoDte));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(exportadorBoletas.nombreArchivo(LocalDateTime.now()),
                        StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(csv);
    }

    @PostMapping("/documentos/{id}/estado")
    public DocumentoDto actualizarEstado(@PathVariable Long id) {
        contextoOptica.exigirMostrador();
        return servicioDte.actualizarEstado(contextoOptica.opticaId(), id);
    }

    /**
     * Reintenta una boleta rechazada emitiendo un documento nuevo con el
     * siguiente folio. La rechazada se conserva como historial.
     */
    @PostMapping("/documentos/{id}/reintentar")
    public DocumentoDto reintentar(@PathVariable Long id) {
        contextoOptica.exigirMostrador();
        return servicioDte.reintentar(contextoOptica.opticaId(), id);
    }

    /**
     * Anula una boleta emitiendo una nota de credito. Es un acto
     * administrativo: el vendedor emite, el dueno anula.
     */
    @PostMapping("/documentos/{id}/anular")
    public DocumentoDto anular(@PathVariable Long id,
                               @Valid @RequestBody SolicitudAnulacion solicitud) {
        contextoOptica.exigirAdmin();
        return servicioDte.anular(contextoOptica.opticaId(), id, solicitud.motivo());
    }

    @GetMapping("/documentos/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        contextoOptica.exigirMostrador();
        byte[] contenido = servicioDte.generarPdf(contextoOptica.opticaId(), id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("boleta-" + id + ".pdf", StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(contenido);
    }

    /**
     * Vista previa del ticket para la pantalla de Ajustes.
     *
     * <p>Devuelve la misma imagen que se manda a la termica, armada con datos de
     * ejemplo. No consume folios ni emite nada: sirve para que el usuario vea
     * como queda su boleta antes de la primera venta.
     *
     * @param timbre {@code true} para la boleta electronica (con timbre),
     *               {@code false} para el comprobante no fiscal
     */
    @GetMapping("/mi-optica/ticket.png")
    public ResponseEntity<byte[]> vistaPreviaTicket(
            @RequestParam(name = "timbre", defaultValue = "true") boolean timbre) {
        contextoOptica.exigirMostrador();
        byte[] contenido = servicioDte.vistaPreviaTicket(contextoOptica.opticaId(), timbre);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_PNG);
        headers.setContentDisposition(ContentDisposition.inline()
                .filename(timbre ? "boleta-ejemplo.png" : "comprobante-ejemplo.png",
                        StandardCharsets.UTF_8)
                .build());
        // El ejemplo se rearma si cambian los datos del emisor o el pie, asi que
        // no se puede cachear.
        headers.setCacheControl(CacheControl.noStore());
        return ResponseEntity.ok().headers(headers).body(contenido);
    }

    /**
     * Ticket de la venta como imagen monocroma de 72 mm, lista para la termica.
     *
     * <p>Se arma en el servidor y no en el navegador porque el timbre
     * electronico (PDF417) tiene que caer en puntos enteros del cabezal. El
     * navegador ubica cada elemento en coordenadas fraccionarias y antialiasa
     * los bordes, lo que convierte los modulos del codigo en gris: medido en
     * Chromium a 203 dpi, el timbre salia con 41,8% de pixeles grises.
     *
     * <p>Se entrega PNG y no PDF porque el visor de PDF de Chrome ignora
     * {@code window.print()}. Una imagen se imprime desde el documento normal,
     * donde {@code print()} si funciona.
     *
     * <p>Sin {@code documentoId} se devuelve el comprobante no fiscal, que no
     * lleva timbre.
     */
    @GetMapping("/ordenes/{ordenId}/ticket.png")
    public ResponseEntity<byte[]> ticket(@PathVariable Long ordenId,
                                         @RequestParam(required = false) Long documentoId) {
        contextoOptica.exigirMostrador();
        byte[] contenido = servicioDte.ticket(
                contextoOptica.opticaId(), ordenId, documentoId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_PNG);
        headers.setContentDisposition(ContentDisposition.inline()
                .filename("ticket-" + ordenId + ".png", StandardCharsets.UTF_8)
                .build());
        // El ticket se arma al vuelo desde datos que cambian (pagos, estado del
        // documento), asi que no se puede cachear.
        headers.setCacheControl(CacheControl.noStore());
        return ResponseEntity.ok().headers(headers).body(contenido);
    }
}
