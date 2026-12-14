package cl.opticas.api.suscripciones;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Suscripcion de una optica (sucursal). Se cobra por optica, asi que cada
 * sucursal tiene su propia suscripcion.
 */
@Entity
@Table(name = "suscripciones")
public class Suscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id", nullable = false)
    private Long opticaId;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Ciclo ciclo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSuscripcion estado;

    @Column(nullable = false)
    private LocalDate inicio;

    /** Nulo en planes permanentes: la suscripcion no vence. */
    @Column
    private LocalDate fin;

    @Column(name = "monto_clp", nullable = false)
    private long montoClp;

    /** Promocion aplicada al contratar. Nulo si no hubo oferta. */
    @Column(name = "promocion_id")
    private Long promocionId;

    /** Descuento aplicado sobre el precio de lista, en pesos. */
    @Column(name = "descuento_clp", nullable = false)
    private long descuentoClp;

    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn = LocalDateTime.now();

    @Column(name = "actualizada_en", nullable = false)
    private LocalDateTime actualizadaEn = LocalDateTime.now();

    /** Un plan permanente no vence: solo depende del estado. */
    public boolean esPermanente() {
        return ciclo == Ciclo.PERMANENTE;
    }

    /** Vigente significa que la optica puede operar. */
    public boolean vigente(LocalDate hoy) {
        return (estado == EstadoSuscripcion.PRUEBA || estado == EstadoSuscripcion.ACTIVA)
                && (fin == null || !fin.isBefore(hoy));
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

    public EstadoSuscripcion getEstado() {
        return estado;
    }

    public void setEstado(EstadoSuscripcion estado) {
        this.estado = estado;
    }

    public LocalDate getInicio() {
        return inicio;
    }

    public void setInicio(LocalDate inicio) {
        this.inicio = inicio;
    }

    public LocalDate getFin() {
        return fin;
    }

    public void setFin(LocalDate fin) {
        this.fin = fin;
    }

    public long getMontoClp() {
        return montoClp;
    }

    public void setMontoClp(long montoClp) {
        this.montoClp = montoClp;
    }

    public LocalDateTime getCreadaEn() {
        return creadaEn;
    }

    public void setCreadaEn(LocalDateTime creadaEn) {
        this.creadaEn = creadaEn;
    }

    public LocalDateTime getActualizadaEn() {
        return actualizadaEn;
    }

    public void setActualizadaEn(LocalDateTime actualizadaEn) {
        this.actualizadaEn = actualizadaEn;
    }

    public Long getPromocionId() {
        return promocionId;
    }

    public void setPromocionId(Long promocionId) {
        this.promocionId = promocionId;
    }

    public long getDescuentoClp() {
        return descuentoClp;
    }

    public void setDescuentoClp(long descuentoClp) {
        this.descuentoClp = descuentoClp;
    }
}
