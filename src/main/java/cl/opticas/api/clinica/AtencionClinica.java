package cl.opticas.api.clinica;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Ficha clinica de una atencion optometrica. Es el registro que exige el
 * Decreto 41/2012 y que respalda la receta emitida.
 */
@Entity
@Table(name = "atenciones_clinicas")
public class AtencionClinica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id", nullable = false)
    private Long opticaId;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    @Column(name = "profesional_id", nullable = false)
    private Long profesionalId;

    @Column(name = "cita_id")
    private Long citaId;

    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora = LocalDateTime.now();

    @Column(name = "motivo_consulta", length = 300)
    private String motivoConsulta;

    @Column(columnDefinition = "TEXT")
    private String antecedentes;

    @Column(name = "usa_lentes", nullable = false)
    private boolean usaLentes;

    @Column(name = "cirugia_refractiva", nullable = false)
    private boolean cirugiaRefractiva;

    @Column(nullable = false)
    private boolean diabetes;

    @Column(name = "av_lejos_od_sc", precision = 3, scale = 2)
    private BigDecimal avLejosOdSc;

    @Column(name = "av_lejos_oi_sc", precision = 3, scale = 2)
    private BigDecimal avLejosOiSc;

    @Column(name = "av_lejos_od_cc", precision = 3, scale = 2)
    private BigDecimal avLejosOdCc;

    @Column(name = "av_lejos_oi_cc", precision = 3, scale = 2)
    private BigDecimal avLejosOiCc;

    @Column(name = "av_cerca_od_sc", precision = 3, scale = 2)
    private BigDecimal avCercaOdSc;

    @Column(name = "av_cerca_oi_sc", precision = 3, scale = 2)
    private BigDecimal avCercaOiSc;

    @Column(name = "av_cerca_od_cc", precision = 3, scale = 2)
    private BigDecimal avCercaOdCc;

    @Column(name = "av_cerca_oi_cc", precision = 3, scale = 2)
    private BigDecimal avCercaOiCc;

    @Column(name = "obj_od_esfera", precision = 5, scale = 2)
    private BigDecimal objOdEsfera;

    @Column(name = "obj_od_cilindro", precision = 5, scale = 2)
    private BigDecimal objOdCilindro;

    @Column(name = "obj_od_eje")
    private Integer objOdEje;

    @Column(name = "obj_oi_esfera", precision = 5, scale = 2)
    private BigDecimal objOiEsfera;

    @Column(name = "obj_oi_cilindro", precision = 5, scale = 2)
    private BigDecimal objOiCilindro;

    @Column(name = "obj_oi_eje")
    private Integer objOiEje;

    @Column(name = "pio_od", precision = 4, scale = 1)
    private BigDecimal pioOd;

    @Column(name = "pio_oi", precision = 4, scale = 1)
    private BigDecimal pioOi;

    @Column(name = "diagnostico_cie10", length = 10)
    private String diagnosticoCie10;

    @Column(name = "diagnostico_texto", length = 300)
    private String diagnosticoTexto;

    @Column(columnDefinition = "TEXT")
    private String plan;

    @Column(nullable = false)
    private boolean derivado;

    @Column(name = "motivo_derivacion", length = 300)
    private String motivoDerivacion;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    @Column(name = "creado_por")
    private Long creadoPor;

    /** SHA-256 del contenido clinico. Nulo mientras la ficha no se firma. */
    @Column(name = "hash_sha256", length = 64)
    private String hashSha256;

    @Column(name = "firmado_en")
    private LocalDateTime firmadoEn;

    @Column(name = "firmado_por")
    private Long firmadoPor;

    public Long getId() {
        return id;
    }

    public Long getOpticaId() {
        return opticaId;
    }

    public void setOpticaId(Long opticaId) {
        this.opticaId = opticaId;
    }

    public Long getClienteId() {
        return clienteId;
    }

    public void setClienteId(Long clienteId) {
        this.clienteId = clienteId;
    }

    public Long getProfesionalId() {
        return profesionalId;
    }

    public void setProfesionalId(Long profesionalId) {
        this.profesionalId = profesionalId;
    }

    public Long getCitaId() {
        return citaId;
    }

    public void setCitaId(Long citaId) {
        this.citaId = citaId;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public void setFechaHora(LocalDateTime fechaHora) {
        this.fechaHora = fechaHora;
    }

    public String getMotivoConsulta() {
        return motivoConsulta;
    }

    public void setMotivoConsulta(String motivoConsulta) {
        this.motivoConsulta = motivoConsulta;
    }

    public String getAntecedentes() {
        return antecedentes;
    }

    public void setAntecedentes(String antecedentes) {
        this.antecedentes = antecedentes;
    }

    public boolean isUsaLentes() {
        return usaLentes;
    }

    public void setUsaLentes(boolean usaLentes) {
        this.usaLentes = usaLentes;
    }

    public boolean isCirugiaRefractiva() {
        return cirugiaRefractiva;
    }

    public void setCirugiaRefractiva(boolean cirugiaRefractiva) {
        this.cirugiaRefractiva = cirugiaRefractiva;
    }

    public boolean isDiabetes() {
        return diabetes;
    }

    public void setDiabetes(boolean diabetes) {
        this.diabetes = diabetes;
    }

    public BigDecimal getAvLejosOdSc() {
        return avLejosOdSc;
    }

    public void setAvLejosOdSc(BigDecimal avLejosOdSc) {
        this.avLejosOdSc = avLejosOdSc;
    }

    public BigDecimal getAvLejosOiSc() {
        return avLejosOiSc;
    }

    public void setAvLejosOiSc(BigDecimal avLejosOiSc) {
        this.avLejosOiSc = avLejosOiSc;
    }

    public BigDecimal getAvLejosOdCc() {
        return avLejosOdCc;
    }

    public void setAvLejosOdCc(BigDecimal avLejosOdCc) {
        this.avLejosOdCc = avLejosOdCc;
    }

    public BigDecimal getAvLejosOiCc() {
        return avLejosOiCc;
    }

    public void setAvLejosOiCc(BigDecimal avLejosOiCc) {
        this.avLejosOiCc = avLejosOiCc;
    }

    public BigDecimal getAvCercaOdSc() {
        return avCercaOdSc;
    }

    public void setAvCercaOdSc(BigDecimal avCercaOdSc) {
        this.avCercaOdSc = avCercaOdSc;
    }

    public BigDecimal getAvCercaOiSc() {
        return avCercaOiSc;
    }

    public void setAvCercaOiSc(BigDecimal avCercaOiSc) {
        this.avCercaOiSc = avCercaOiSc;
    }

    public BigDecimal getAvCercaOdCc() {
        return avCercaOdCc;
    }

    public void setAvCercaOdCc(BigDecimal avCercaOdCc) {
        this.avCercaOdCc = avCercaOdCc;
    }

    public BigDecimal getAvCercaOiCc() {
        return avCercaOiCc;
    }

    public void setAvCercaOiCc(BigDecimal avCercaOiCc) {
        this.avCercaOiCc = avCercaOiCc;
    }

    public BigDecimal getObjOdEsfera() {
        return objOdEsfera;
    }

    public void setObjOdEsfera(BigDecimal objOdEsfera) {
        this.objOdEsfera = objOdEsfera;
    }

    public BigDecimal getObjOdCilindro() {
        return objOdCilindro;
    }

    public void setObjOdCilindro(BigDecimal objOdCilindro) {
        this.objOdCilindro = objOdCilindro;
    }

    public Integer getObjOdEje() {
        return objOdEje;
    }

    public void setObjOdEje(Integer objOdEje) {
        this.objOdEje = objOdEje;
    }

    public BigDecimal getObjOiEsfera() {
        return objOiEsfera;
    }

    public void setObjOiEsfera(BigDecimal objOiEsfera) {
        this.objOiEsfera = objOiEsfera;
    }

    public BigDecimal getObjOiCilindro() {
        return objOiCilindro;
    }

    public void setObjOiCilindro(BigDecimal objOiCilindro) {
        this.objOiCilindro = objOiCilindro;
    }

    public Integer getObjOiEje() {
        return objOiEje;
    }

    public void setObjOiEje(Integer objOiEje) {
        this.objOiEje = objOiEje;
    }

    public BigDecimal getPioOd() {
        return pioOd;
    }

    public void setPioOd(BigDecimal pioOd) {
        this.pioOd = pioOd;
    }

    public BigDecimal getPioOi() {
        return pioOi;
    }

    public void setPioOi(BigDecimal pioOi) {
        this.pioOi = pioOi;
    }

    public String getDiagnosticoCie10() {
        return diagnosticoCie10;
    }

    public void setDiagnosticoCie10(String diagnosticoCie10) {
        this.diagnosticoCie10 = diagnosticoCie10;
    }

    public String getDiagnosticoTexto() {
        return diagnosticoTexto;
    }

    public void setDiagnosticoTexto(String diagnosticoTexto) {
        this.diagnosticoTexto = diagnosticoTexto;
    }

    public String getPlan() {
        return plan;
    }

    public void setPlan(String plan) {
        this.plan = plan;
    }

    public boolean isDerivado() {
        return derivado;
    }

    public void setDerivado(boolean derivado) {
        this.derivado = derivado;
    }

    public String getMotivoDerivacion() {
        return motivoDerivacion;
    }

    public void setMotivoDerivacion(String motivoDerivacion) {
        this.motivoDerivacion = motivoDerivacion;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    public Long getCreadoPor() {
        return creadoPor;
    }

    public void setCreadoPor(Long creadoPor) {
        this.creadoPor = creadoPor;
    }

    public String getHashSha256() {
        return hashSha256;
    }

    public void setHashSha256(String hashSha256) {
        this.hashSha256 = hashSha256;
    }

    public LocalDateTime getFirmadoEn() {
        return firmadoEn;
    }

    public void setFirmadoEn(LocalDateTime firmadoEn) {
        this.firmadoEn = firmadoEn;
    }

    public Long getFirmadoPor() {
        return firmadoPor;
    }

    public void setFirmadoPor(Long firmadoPor) {
        this.firmadoPor = firmadoPor;
    }
}
