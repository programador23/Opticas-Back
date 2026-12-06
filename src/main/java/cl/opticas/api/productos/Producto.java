package cl.opticas.api.productos;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "productos")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id", nullable = false)
    private Long opticaId;

    @Column(name = "sucursal_id", nullable = false)
    private Long sucursalId;

    @Column(length = 60)
    private String sku;

    @Column(nullable = false, length = 30)
    private String tipo;

    @Column(length = 100)
    private String marca;

    @Column(length = 120)
    private String modelo;

    @Column(length = 60)
    private String color;

    @Column(length = 60)
    private String material;

    @Column(name = "tipo_cristal", length = 40)
    private String tipoCristal;

    @Column(length = 200)
    private String tratamientos;

    @Column(name = "precio_venta_clp", nullable = false)
    private long precioVentaClp;

    @Column(name = "costo_clp", nullable = false)
    private long costoClp;

    @Column(name = "stock_actual", nullable = false)
    private int stockActual;

    @Column(name = "stock_minimo", nullable = false)
    private int stockMinimo;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    public String descripcion() {
        StringBuilder sb = new StringBuilder();
        if (marca != null && !marca.isBlank()) {
            sb.append(marca);
        }
        if (modelo != null && !modelo.isBlank()) {
            sb.append(sb.isEmpty() ? "" : " ").append(modelo);
        }
        if (tipoCristal != null && !tipoCristal.isBlank()) {
            sb.append(sb.isEmpty() ? "" : " ").append(tipoCristal);
        }
        if (tratamientos != null && !tratamientos.isBlank()) {
            sb.append(sb.isEmpty() ? "" : " - ").append(tratamientos);
        }
        if (color != null && !color.isBlank()) {
            sb.append(sb.isEmpty() ? "" : " (").append(color).append(sb.isEmpty() ? "" : ")");
        }
        return sb.isEmpty() ? tipo : sb.toString();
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

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = marca;
    }

    public String getModelo() {
        return modelo;
    }

    public void setModelo(String modelo) {
        this.modelo = modelo;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String material) {
        this.material = material;
    }

    public String getTipoCristal() {
        return tipoCristal;
    }

    public void setTipoCristal(String tipoCristal) {
        this.tipoCristal = tipoCristal;
    }

    public String getTratamientos() {
        return tratamientos;
    }

    public void setTratamientos(String tratamientos) {
        this.tratamientos = tratamientos;
    }

    public long getPrecioVentaClp() {
        return precioVentaClp;
    }

    public void setPrecioVentaClp(long precioVentaClp) {
        this.precioVentaClp = precioVentaClp;
    }

    public long getCostoClp() {
        return costoClp;
    }

    public void setCostoClp(long costoClp) {
        this.costoClp = costoClp;
    }

    public int getStockActual() {
        return stockActual;
    }

    public void setStockActual(int stockActual) {
        this.stockActual = stockActual;
    }

    public int getStockMinimo() {
        return stockMinimo;
    }

    public void setStockMinimo(int stockMinimo) {
        this.stockMinimo = stockMinimo;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }
}
