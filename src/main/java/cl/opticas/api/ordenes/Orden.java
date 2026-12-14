package cl.opticas.api.ordenes;

import cl.opticas.api.comun.EstadoOrden;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ordenes")
public class Orden {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id", nullable = false)
    private Long opticaId;

    @Column(name = "sucursal_id", nullable = false)
    private Long sucursalId;

    @Column(name = "numero_orden", nullable = false)
    private Long numeroOrden;

    /** NULL = venta a consumidor final sin cliente registrado. */
    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(name = "receta_id")
    private Long recetaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EstadoOrden estado = EstadoOrden.COTIZACION;

    @Column(name = "fecha_prometida")
    private LocalDate fechaPrometida;

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    @Column(name = "subtotal_clp", nullable = false)
    private long subtotalClp;

    @Column(name = "descuento_clp", nullable = false)
    private long descuentoClp;

    @Column(name = "total_clp", nullable = false)
    private long totalClp;

    @Column(name = "costo_total_clp", nullable = false)
    private long costoTotalClp;

    @Column(name = "armazon_propio", nullable = false)
    private boolean armazonPropio;

    @Column(name = "creado_por")
    private Long creadoPor;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn = LocalDateTime.now();

    @Column(name = "entregado_en")
    private LocalDateTime entregadoEn;

    @OneToMany(mappedBy = "orden", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<OrdenItem> items = new ArrayList<>();

    public void agregarItem(OrdenItem item) {
        item.setOrden(this);
        items.add(item);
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

    public Long getSucursalId() {
        return sucursalId;
    }

    public void setSucursalId(Long sucursalId) {
        this.sucursalId = sucursalId;
    }

    public Long getNumeroOrden() {
        return numeroOrden;
    }

    public void setNumeroOrden(Long numeroOrden) {
        this.numeroOrden = numeroOrden;
    }

    public Long getClienteId() {
        return clienteId;
    }

    public void setClienteId(Long clienteId) {
        this.clienteId = clienteId;
    }

    public Long getRecetaId() {
        return recetaId;
    }

    public void setRecetaId(Long recetaId) {
        this.recetaId = recetaId;
    }

    public EstadoOrden getEstado() {
        return estado;
    }

    public void setEstado(EstadoOrden estado) {
        this.estado = estado;
    }

    public LocalDate getFechaPrometida() {
        return fechaPrometida;
    }

    public void setFechaPrometida(LocalDate fechaPrometida) {
        this.fechaPrometida = fechaPrometida;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    public long getSubtotalClp() {
        return subtotalClp;
    }

    public void setSubtotalClp(long subtotalClp) {
        this.subtotalClp = subtotalClp;
    }

    public long getDescuentoClp() {
        return descuentoClp;
    }

    public void setDescuentoClp(long descuentoClp) {
        this.descuentoClp = descuentoClp;
    }

    public long getTotalClp() {
        return totalClp;
    }

    public void setTotalClp(long totalClp) {
        this.totalClp = totalClp;
    }

    public long getCostoTotalClp() {
        return costoTotalClp;
    }

    public void setCostoTotalClp(long costoTotalClp) {
        this.costoTotalClp = costoTotalClp;
    }

    public boolean isArmazonPropio() {
        return armazonPropio;
    }

    public void setArmazonPropio(boolean armazonPropio) {
        this.armazonPropio = armazonPropio;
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

    public LocalDateTime getEntregadoEn() {
        return entregadoEn;
    }

    public void setEntregadoEn(LocalDateTime entregadoEn) {
        this.entregadoEn = entregadoEn;
    }

    public List<OrdenItem> getItems() {
        return items;
    }

    public void setItems(List<OrdenItem> items) {
        this.items = items;
    }
}
