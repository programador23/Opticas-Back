package cl.opticas.api.ordenes;

import cl.opticas.api.comun.TipoItemOrden;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "orden_items")
public class OrdenItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id", nullable = false)
    private Orden orden;

    @Column(name = "producto_id")
    private Long productoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoItemOrden tipo;

    @Column(nullable = false, length = 250)
    private String descripcion;

    @Column(nullable = false)
    private int cantidad = 1;

    @Column(name = "precio_unitario_clp", nullable = false)
    private long precioUnitarioClp;

    @Column(name = "costo_unitario_clp", nullable = false)
    private long costoUnitarioClp;

    @Column(name = "descuenta_stock", nullable = false)
    private boolean descuentaStock;

    public long subtotal() {
        return precioUnitarioClp * cantidad;
    }

    public long costoTotal() {
        return costoUnitarioClp * cantidad;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Orden getOrden() {
        return orden;
    }

    public void setOrden(Orden orden) {
        this.orden = orden;
    }

    public Long getProductoId() {
        return productoId;
    }

    public void setProductoId(Long productoId) {
        this.productoId = productoId;
    }

    public TipoItemOrden getTipo() {
        return tipo;
    }

    public void setTipo(TipoItemOrden tipo) {
        this.tipo = tipo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public int getCantidad() {
        return cantidad;
    }

    public void setCantidad(int cantidad) {
        this.cantidad = cantidad;
    }

    public long getPrecioUnitarioClp() {
        return precioUnitarioClp;
    }

    public void setPrecioUnitarioClp(long precioUnitarioClp) {
        this.precioUnitarioClp = precioUnitarioClp;
    }

    public long getCostoUnitarioClp() {
        return costoUnitarioClp;
    }

    public void setCostoUnitarioClp(long costoUnitarioClp) {
        this.costoUnitarioClp = costoUnitarioClp;
    }

    public boolean isDescuentaStock() {
        return descuentaStock;
    }

    public void setDescuentaStock(boolean descuentaStock) {
        this.descuentaStock = descuentaStock;
    }
}
