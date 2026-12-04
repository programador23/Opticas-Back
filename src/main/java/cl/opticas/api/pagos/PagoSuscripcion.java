package cl.opticas.api.pagos;

import cl.opticas.api.suscripciones.Ciclo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Cobro de una suscripcion a traves de Mercado Pago. Se crea en estado
 * PENDIENTE al abrir el checkout y pasa a APROBADO cuando el proveedor
 * confirma el pago; recien entonces se activa la suscripcion.
 */
@Entity
@Table(name = "pagos_suscripcion")
public class PagoSuscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id", nullable = false)
    private Long opticaId;

    /** Se completa cuando el pago se aprueba y se crea la suscripcion. */
    @Column(name = "suscripcion_id")
    private Long suscripcionId;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Ciclo ciclo;

    @Column(name = "monto_clp", nullable = false)
    private long montoClp;

    @Column(name = "descuento_clp", nullable = false)
    private long descuentoClp;

    @Column(name = "promocion_id")
    private Long promocionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPago estado = EstadoPago.PENDIENTE;

    @Column(nullable = false, length = 20)
    private String proveedor = "MERCADO_PAGO";

    @Column(name = "preferencia_id", length = 120)
    private String preferenciaId;

    @Column(name = "pago_externo_id", length = 120)
    private String pagoExternoId;

    @Column(name = "url_checkout", length = 500)
    private String urlCheckout;

    @Column(name = "creado_por")
    private Long creadoPor;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn = LocalDateTime.now();

    @Column(name = "pagado_en")
    private LocalDateTime pagadoEn;

    public boolean pendiente() {
        return estado == EstadoPago.PENDIENTE;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getOpticaId() {
        return opticaId;
    }

    public void setOpticaId(Long opticaId) {
        this.opticaId = opticaId;
    }

    public Long getSuscripcionId() {
        return suscripcionId;
    }

    public void setSuscripcionId(Long suscripcionId) {
        this.suscripcionId = suscripcionId;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public Ciclo getCiclo() {
        return ciclo;
    }

    public void setCiclo(Ciclo ciclo) {
        this.ciclo = ciclo;
    }

    public long getMontoClp() {
        return montoClp;
    }

    public void setMontoClp(long montoClp) {
        this.montoClp = montoClp;
    }

    public long getDescuentoClp() {
        return descuentoClp;
    }

    public void setDescuentoClp(long descuentoClp) {
        this.descuentoClp = descuentoClp;
    }

    public Long getPromocionId() {
        return promocionId;
    }

    public void setPromocionId(Long promocionId) {
        this.promocionId = promocionId;
    }

    public EstadoPago getEstado() {
        return estado;
    }

    public void setEstado(EstadoPago estado) {
        this.estado = estado;
    }

    public String getProveedor() {
        return proveedor;
    }

    public void setProveedor(String proveedor) {
        this.proveedor = proveedor;
    }

    public String getPreferenciaId() {
        return preferenciaId;
    }

    public void setPreferenciaId(String preferenciaId) {
        this.preferenciaId = preferenciaId;
    }

    public String getPagoExternoId() {
        return pagoExternoId;
    }

    public void setPagoExternoId(String pagoExternoId) {
        this.pagoExternoId = pagoExternoId;
    }

    public String getUrlCheckout() {
        return urlCheckout;
    }

    public void setUrlCheckout(String urlCheckout) {
        this.urlCheckout = urlCheckout;
    }

    public Long getCreadoPor() {
        return creadoPor;
    }

    public void setCreadoPor(Long creadoPor) {
        this.creadoPor = creadoPor;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    public LocalDateTime getActualizadoEn() {
        return actualizadoEn;
    }

    public void setActualizadoEn(LocalDateTime actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }

    public LocalDateTime getPagadoEn() {
        return pagadoEn;
    }

    public void setPagadoEn(LocalDateTime pagadoEn) {
        this.pagadoEn = pagadoEn;
    }
}
