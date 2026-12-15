package cl.opticas.api.suscripciones;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Plan comercial de la plataforma. */
@Entity
@Table(name = "planes")
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(length = 300)
    private String descripcion;

    @Column(name = "precio_mensual_clp", nullable = false)
    private long precioMensualClp;

    @Column(name = "precio_anual_clp", nullable = false)
    private long precioAnualClp;

    /** Plan de pago unico: se cobra una vez y no vence. */
    @Column(nullable = false)
    private boolean permanente;

    /** Precio unico del plan permanente. Nulo si el plan no es permanente. */
    @Column(name = "precio_permanente_clp")
    private Long precioPermanenteClp;

    /** Nulo significa usuarios ilimitados. */
    @Column(name = "max_usuarios")
    private Integer maxUsuarios;

    /** Nulo significa sucursales ilimitadas. */
    @Column(name = "max_sucursales")
    private Integer maxSucursales;

    /** Precio mensual por cada sucursal extra. Nulo si no se cobra. */
    @Column(name = "precio_sucursal_extra_clp")
    private Long precioSucursalExtraClp;

    @Column(nullable = false)
    private boolean destacado;

    @Column(nullable = false)
    private int orden;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "actualizada_en", nullable = false)
    private LocalDateTime actualizadaEn = LocalDateTime.now();

    /** Precio de oferta mensual. Nulo significa que no hay oferta. */
    @Column(name = "oferta_mensual_clp")
    private Long ofertaMensualClp;

    /** Precio de oferta anual. Nulo significa que no hay oferta. */
    @Column(name = "oferta_anual_clp")
    private Long ofertaAnualClp;

    /** Fin de la oferta. Nulo con oferta cargada significa oferta permanente. */
    @Column(name = "oferta_hasta")
    private LocalDate ofertaHasta;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public long getPrecioMensualClp() {
        return precioMensualClp;
    }

    public void setPrecioMensualClp(long precioMensualClp) {
        this.precioMensualClp = precioMensualClp;
    }

    public long getPrecioAnualClp() {
        return precioAnualClp;
    }

    public void setPrecioAnualClp(long precioAnualClp) {
        this.precioAnualClp = precioAnualClp;
    }

    public boolean isPermanente() {
        return permanente;
    }

    public void setPermanente(boolean permanente) {
        this.permanente = permanente;
    }

    public Long getPrecioPermanenteClp() {
        return precioPermanenteClp;
    }

    public void setPrecioPermanenteClp(Long precioPermanenteClp) {
        this.precioPermanenteClp = precioPermanenteClp;
    }

    public Integer getMaxUsuarios() {
        return maxUsuarios;
    }

    public void setMaxUsuarios(Integer maxUsuarios) {
        this.maxUsuarios = maxUsuarios;
    }

    public Integer getMaxSucursales() {
        return maxSucursales;
    }

    public void setMaxSucursales(Integer maxSucursales) {
        this.maxSucursales = maxSucursales;
    }

    public Long getPrecioSucursalExtraClp() {
        return precioSucursalExtraClp;
    }

    public void setPrecioSucursalExtraClp(Long precioSucursalExtraClp) {
        this.precioSucursalExtraClp = precioSucursalExtraClp;
    }

    public boolean isDestacado() {
        return destacado;
    }

    public void setDestacado(boolean destacado) {
        this.destacado = destacado;
    }

    public int getOrden() {
        return orden;
    }

    public void setOrden(int orden) {
        this.orden = orden;
    }

    public Long getOfertaMensualClp() {
        return ofertaMensualClp;
    }

    public void setOfertaMensualClp(Long ofertaMensualClp) {
        this.ofertaMensualClp = ofertaMensualClp;
    }

    public Long getOfertaAnualClp() {
        return ofertaAnualClp;
    }

    public void setOfertaAnualClp(Long ofertaAnualClp) {
        this.ofertaAnualClp = ofertaAnualClp;
    }

    public LocalDate getOfertaHasta() {
        return ofertaHasta;
    }

    public void setOfertaHasta(LocalDate ofertaHasta) {
        this.ofertaHasta = ofertaHasta;
    }

    public LocalDateTime getActualizadaEn() {
        return actualizadaEn;
    }

    public void setActualizadaEn(LocalDateTime actualizadaEn) {
        this.actualizadaEn = actualizadaEn;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
