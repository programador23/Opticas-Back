package cl.opticas.api.recetas;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "recetas")
public class Receta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id", nullable = false)
    private Long opticaId;

    @Column(name = "folio_libro")
    private Long folioLibro;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    /** Atencion clinica que respalda esta receta. Nula en las recetas antiguas. */
    @Column(name = "atencion_id")
    private Long atencionId;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Column(name = "fecha_despacho", nullable = false)
    private LocalDate fechaDespacho = LocalDate.now();

    @Column(name = "profesional_nombre", nullable = false, length = 150)
    private String profesionalNombre;

    @Column(name = "profesional_rut", length = 20)
    private String profesionalRut;

    @Column(name = "tipo_uso", nullable = false, length = 40)
    private String tipoUso;

    @Column(name = "od_esfera", precision = 5, scale = 2)
    private BigDecimal odEsfera;

    @Column(name = "od_cilindro", precision = 5, scale = 2)
    private BigDecimal odCilindro;

    @Column(name = "od_eje")
    private Integer odEje;

    @Column(name = "od_adicion", precision = 5, scale = 2)
    private BigDecimal odAdicion;

    @Column(name = "od_dp", precision = 4, scale = 1)
    private BigDecimal odDp;

    @Column(name = "od_altura", precision = 4, scale = 1)
    private BigDecimal odAltura;

    @Column(name = "oi_esfera", precision = 5, scale = 2)
    private BigDecimal oiEsfera;

    @Column(name = "oi_cilindro", precision = 5, scale = 2)
    private BigDecimal oiCilindro;

    @Column(name = "oi_eje")
    private Integer oiEje;

    @Column(name = "oi_adicion", precision = 5, scale = 2)
    private BigDecimal oiAdicion;

    @Column(name = "oi_dp", precision = 4, scale = 1)
    private BigDecimal oiDp;

    @Column(name = "oi_altura", precision = 4, scale = 1)
    private BigDecimal oiAltura;

    @Column(nullable = false, length = 20)
    private String estado = "BORRADOR";

    @Column(name = "motivo_anulacion", columnDefinition = "TEXT")
    private String motivoAnulacion;

    @Column(name = "anulada_en")
    private LocalDateTime anuladaEn;

    @Column(name = "anulada_por")
    private Long anuladaPor;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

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

    public Long getFolioLibro() {
        return folioLibro;
    }

    public void setFolioLibro(Long folioLibro) {
        this.folioLibro = folioLibro;
    }

    public Long getClienteId() {
        return clienteId;
    }

    public void setClienteId(Long clienteId) {
        this.clienteId = clienteId;
    }

    public Long getAtencionId() {
        return atencionId;
    }

    public void setAtencionId(Long atencionId) {
        this.atencionId = atencionId;
    }

    public LocalDate getFechaEmision() {
        return fechaEmision;
    }

    public void setFechaEmision(LocalDate fechaEmision) {
        this.fechaEmision = fechaEmision;
    }

    public LocalDate getFechaDespacho() {
        return fechaDespacho;
    }

    public void setFechaDespacho(LocalDate fechaDespacho) {
        this.fechaDespacho = fechaDespacho;
    }

    public String getProfesionalNombre() {
        return profesionalNombre;
    }

    public void setProfesionalNombre(String profesionalNombre) {
        this.profesionalNombre = profesionalNombre;
    }

    public String getProfesionalRut() {
        return profesionalRut;
    }

    public void setProfesionalRut(String profesionalRut) {
        this.profesionalRut = profesionalRut;
    }

    public String getTipoUso() {
        return tipoUso;
    }

    public void setTipoUso(String tipoUso) {
        this.tipoUso = tipoUso;
    }

    public BigDecimal getOdEsfera() {
        return odEsfera;
    }

    public void setOdEsfera(BigDecimal odEsfera) {
        this.odEsfera = odEsfera;
    }

    public BigDecimal getOdCilindro() {
        return odCilindro;
    }

    public void setOdCilindro(BigDecimal odCilindro) {
        this.odCilindro = odCilindro;
    }

    public Integer getOdEje() {
        return odEje;
    }

    public void setOdEje(Integer odEje) {
        this.odEje = odEje;
    }

    public BigDecimal getOdAdicion() {
        return odAdicion;
    }

    public void setOdAdicion(BigDecimal odAdicion) {
        this.odAdicion = odAdicion;
    }

    public BigDecimal getOdDp() {
        return odDp;
    }

    public void setOdDp(BigDecimal odDp) {
        this.odDp = odDp;
    }

    public BigDecimal getOdAltura() {
        return odAltura;
    }

    public void setOdAltura(BigDecimal odAltura) {
        this.odAltura = odAltura;
    }

    public BigDecimal getOiEsfera() {
        return oiEsfera;
    }

    public void setOiEsfera(BigDecimal oiEsfera) {
        this.oiEsfera = oiEsfera;
    }

    public BigDecimal getOiCilindro() {
        return oiCilindro;
    }

    public void setOiCilindro(BigDecimal oiCilindro) {
        this.oiCilindro = oiCilindro;
    }

    public Integer getOiEje() {
        return oiEje;
    }

    public void setOiEje(Integer oiEje) {
        this.oiEje = oiEje;
    }

    public BigDecimal getOiAdicion() {
        return oiAdicion;
    }

    public void setOiAdicion(BigDecimal oiAdicion) {
        this.oiAdicion = oiAdicion;
    }

    public BigDecimal getOiDp() {
        return oiDp;
    }

    public void setOiDp(BigDecimal oiDp) {
        this.oiDp = oiDp;
    }

    public BigDecimal getOiAltura() {
        return oiAltura;
    }

    public void setOiAltura(BigDecimal oiAltura) {
        this.oiAltura = oiAltura;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }

    public void setMotivoAnulacion(String motivoAnulacion) {
        this.motivoAnulacion = motivoAnulacion;
    }

    public LocalDateTime getAnuladaEn() {
        return anuladaEn;
    }

    public void setAnuladaEn(LocalDateTime anuladaEn) {
        this.anuladaEn = anuladaEn;
    }

    public Long getAnuladaPor() {
        return anuladaPor;
    }

    public void setAnuladaPor(Long anuladaPor) {
        this.anuladaPor = anuladaPor;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }
}
