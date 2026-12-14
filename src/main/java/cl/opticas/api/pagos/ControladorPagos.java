package cl.opticas.api.pagos;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.auth.UsuarioPrincipal;
import cl.opticas.api.pagos.dto.PagoDto;
import cl.opticas.api.pagos.dto.SolicitudCheckout;
import cl.opticas.api.suscripciones.Ciclo;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Cobro de suscripciones con Mercado Pago. El admin de la optica inicia el
 * checkout de su propia optica; el master puede iniciarlo para cualquiera.
 */
@RestController
@RequestMapping("/api")
public class ControladorPagos {

    private final ServicioPagos servicioPagos;
    private final ContextoOptica contextoOptica;

    public ControladorPagos(ServicioPagos servicioPagos, ContextoOptica contextoOptica) {
        this.servicioPagos = servicioPagos;
        this.contextoOptica = contextoOptica;
    }

    /** Inicia el checkout de la optica activa. */
    @PostMapping("/pagos/checkout")
    public PagoDto checkout(@Valid @RequestBody SolicitudCheckout solicitud) {
        contextoOptica.exigirAdmin();
        UsuarioPrincipal principal = contextoOptica.actual();
        return servicioPagos.crearCheckout(contextoOptica.opticaId(), solicitud.planCodigo(),
                solicitud.ciclo() == null ? null : Ciclo.valueOf(solicitud.ciclo()),
                principal.getId(), principal.getEmail());
    }

    /** Inicia el checkout de una optica concreta. Solo master. */
    @PostMapping("/opticas/{opticaId}/pagos/checkout")
    public PagoDto checkoutParaOptica(@PathVariable Long opticaId,
                                      @Valid @RequestBody SolicitudCheckout solicitud) {
        contextoOptica.exigirMaster();
        UsuarioPrincipal principal = contextoOptica.actual();
        return servicioPagos.crearCheckout(opticaId, solicitud.planCodigo(),
                solicitud.ciclo() == null ? null : Ciclo.valueOf(solicitud.ciclo()),
                principal.getId(), principal.getEmail());
    }

    /** Estado de un pago de la optica activa. */
    @GetMapping("/pagos/{pagoId}")
    public PagoDto estado(@PathVariable Long pagoId) {
        contextoOptica.exigirAdmin();
        return servicioPagos.estado(pagoId, contextoOptica.opticaId());
    }

    /** Cobros de la optica activa. */
    @GetMapping("/pagos")
    public List<PagoDto> listar() {
        contextoOptica.exigirAdmin();
        return servicioPagos.listarPorOptica(contextoOptica.opticaId());
    }

    /** Historial completo de cobros. Solo master. */
    @GetMapping("/pagos/todos")
    public List<PagoDto> listarTodos() {
        contextoOptica.exigirMaster();
        return servicioPagos.listarTodos();
    }

    /**
     * Confirma un pago en modo simulado. Solo existe mientras no haya access
     * token de Mercado Pago configurado.
     */
    @PostMapping("/pagos/{pagoId}/simular-aprobacion")
    public PagoDto simularAprobacion(@PathVariable Long pagoId) {
        contextoOptica.exigirAdmin();
        return servicioPagos.confirmarSimulado(pagoId, contextoOptica.opticaId());
    }

    /**
     * Notificacion de Mercado Pago. Es publica: se autentica con la firma
     * HMAC del encabezado x-signature, no con el token de sesion.
     */
    @PostMapping("/publico/pagos/webhook")
    public void webhook(@RequestHeader(value = "x-signature", required = false) String firma,
                        @RequestHeader(value = "x-request-id", required = false) String requestId,
                        @RequestParam(value = "type", required = false) String tipo,
                        @RequestParam(value = "data.id", required = false) String dataId,
                        @RequestBody(required = false) CuerpoWebhook cuerpo) {
        String idPago = dataId;
        String tipoEvento = tipo;
        if (cuerpo != null) {
            if (idPago == null && cuerpo.data() != null) {
                idPago = cuerpo.data().id();
            }
            if (tipoEvento == null) {
                tipoEvento = cuerpo.type();
            }
        }
        servicioPagos.procesarWebhook(firma, requestId, tipoEvento, idPago, idPago);
    }

    public record CuerpoWebhook(String type, String action, DatosWebhook data) {
    }

    public record DatosWebhook(String id) {
    }
}
