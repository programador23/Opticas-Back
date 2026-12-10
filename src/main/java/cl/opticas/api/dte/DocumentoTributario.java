package cl.opticas.api.dte;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Documento tributario emitido. Los montos y los datos del receptor se
 * congelan al emitir: un cambio posterior en la orden no altera un documento
 * ya timbrado.
 */
@Entity
@Table(name = "documentos_tributarios")
public class DocumentoTributario {

    /** Boleta electronica. Es el unico tipo que emite la plataforma. */
    public static final int BOLETA_ELECTRONICA = 39;

    /** Nota de credito electronica: anula total o parcialmente una boleta. */
    public static final int NOTA_CREDITO = 61;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id", nullable = false)
    private Long opticaId;

    @Column(name = "orden_id")
    private Long ordenId;

    @Column(name = "tipo_dte", nullable = false)
    private Integer tipoDte;

    @Column(nullable = false)
    private Long folio;

    @Column(nullable = false, length = 20)
    private String estado;

    @Column(name = "track_id", length = 100)
    private String trackId;

    @Column(name = "neto_clp", nullable = false)
    private long netoClp;

    @Column(name = "iva_clp", nullable = false)
    private long ivaClp;

    @Column(name = "total_clp", nullable = false)
    private long totalClp;

    @Column(name = "receptor_rut", nullable = false, length = 20)
    private String receptorRut;

    @Column(name = "receptor_nombre", nullable = false, length = 150)
    private String receptorNombre;

    /** Tipo del documento que esta nota de credito anula. Nulo en una boleta. */
    @Column(name = "referencia_tipo_dte")
    private Integer referenciaTipoDte;

    /** Folio del documento anulado. Nulo en una boleta. */
    @Column(name = "referencia_folio")
    private Long referenciaFolio;

    /** Motivo declarado al SII. Obligatorio en una nota de credito. */
    @Column(name = "motivo_anulacion", length = 200)
    private String motivoAnulacion;

    @Column(name = "xml_dte")
    private byte[] xmlDte;

    /**
     * Sobre EnvioBOLETA firmado, tal como se envio al SII.
     *
     * <p>Se necesita para generar el PDF: SimpleAPI arma la representacion
     * impresa desde el sobre (caratula + set de DTE), no desde el DTE suelto.
     */
    @Column(name = "xml_sobre")
    private byte[] xmlSobre;

    @Column(name = "pdf_dte")
    private byte[] pdfDte;

    @Column(name = "respuesta_sii")
    private String respuestaSii;

    @Column(name = "emitido_en", nullable = false)
    private LocalDateTime emitidoEn = LocalDateTime.now();

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn = LocalDateTime.now();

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

    public Long getOrdenId() {
        return ordenId;
    }

    public void setOrdenId(Long ordenId) {
        this.ordenId = ordenId;
    }

    public Integer getTipoDte() {
        return tipoDte;
    }

    public void setTipoDte(Integer tipoDte) {
        this.tipoDte = tipoDte;
    }

    public Long getFolio() {
        return folio;
    }

    public void setFolio(Long folio) {
        this.folio = folio;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getTrackId() {
        return trackId;
    }

    public void setTrackId(String trackId) {
        this.trackId = trackId;
    }

    public long getNetoClp() {
        return netoClp;
    }

    public void setNetoClp(long netoClp) {
        this.netoClp = netoClp;
    }

    public long getIvaClp() {
        return ivaClp;
    }

    public void setIvaClp(long ivaClp) {
        this.ivaClp = ivaClp;
    }

    public long getTotalClp() {
        return totalClp;
    }

    public void setTotalClp(long totalClp) {
        this.totalClp = totalClp;
    }

    public String getReceptorRut() {
        return receptorRut;
    }

    public void setReceptorRut(String receptorRut) {
        this.receptorRut = receptorRut;
    }

    public String getReceptorNombre() {
        return receptorNombre;
    }

    public void setReceptorNombre(String receptorNombre) {
        this.receptorNombre = receptorNombre;
    }

    public Integer getReferenciaTipoDte() {
        return referenciaTipoDte;
    }

    public void setReferenciaTipoDte(Integer referenciaTipoDte) {
        this.referenciaTipoDte = referenciaTipoDte;
    }

    public Long getReferenciaFolio() {
        return referenciaFolio;
    }

    public void setReferenciaFolio(Long referenciaFolio) {
        this.referenciaFolio = referenciaFolio;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }

    public void setMotivoAnulacion(String motivoAnulacion) {
        this.motivoAnulacion = motivoAnulacion;
    }

    public byte[] getXmlDte() {
        return xmlDte;
    }

    public void setXmlDte(byte[] xmlDte) {
        this.xmlDte = xmlDte;
    }

    public byte[] getXmlSobre() {
        return xmlSobre;
    }

    public void setXmlSobre(byte[] xmlSobre) {
        this.xmlSobre = xmlSobre;
    }

    public byte[] getPdfDte() {
        return pdfDte;
    }

    public void setPdfDte(byte[] pdfDte) {
        this.pdfDte = pdfDte;
    }

    public String getRespuestaSii() {
        return respuestaSii;
    }

    public void setRespuestaSii(String respuestaSii) {
        this.respuestaSii = respuestaSii;
    }

    public LocalDateTime getEmitidoEn() {
        return emitidoEn;
    }

    public void setEmitidoEn(LocalDateTime emitidoEn) {
        this.emitidoEn = emitidoEn;
    }

    public LocalDateTime getActualizadoEn() {
        return actualizadoEn;
    }

    public void setActualizadoEn(LocalDateTime actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }
}
