package cl.opticas.api.dte;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Rango de folios autorizado por el SII (CAF). El folio se reserva con
 * bloqueo pesimista, igual que los correlativos de la optica.
 */
@Entity
@Table(name = "folios_caf")
public class FolioCaf {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id", nullable = false)
    private Long opticaId;

    @Column(name = "tipo_dte", nullable = false)
    private Integer tipoDte;

    @Column(name = "folio_desde", nullable = false)
    private Long folioDesde;

    @Column(name = "folio_hasta", nullable = false)
    private Long folioHasta;

    @Column(name = "folio_actual", nullable = false)
    private Long folioActual;

    @Column(name = "xml_caf", nullable = false)
    private byte[] xmlCaf;

    @Column(nullable = false, length = 20)
    private String ambiente;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "descargado_en", nullable = false)
    private LocalDateTime descargadoEn = LocalDateTime.now();

    /** Folios que quedan por usar en este rango. */
    public long disponibles() {
        return folioHasta - folioActual + 1;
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

    public Integer getTipoDte() {
        return tipoDte;
    }

    public void setTipoDte(Integer tipoDte) {
        this.tipoDte = tipoDte;
    }

    public Long getFolioDesde() {
        return folioDesde;
    }

    public void setFolioDesde(Long folioDesde) {
        this.folioDesde = folioDesde;
    }

    public Long getFolioHasta() {
        return folioHasta;
    }

    public void setFolioHasta(Long folioHasta) {
        this.folioHasta = folioHasta;
    }

    public Long getFolioActual() {
        return folioActual;
    }

    public void setFolioActual(Long folioActual) {
        this.folioActual = folioActual;
    }

    public byte[] getXmlCaf() {
        return xmlCaf;
    }

    public void setXmlCaf(byte[] xmlCaf) {
        this.xmlCaf = xmlCaf;
    }

    public String getAmbiente() {
        return ambiente;
    }

    public void setAmbiente(String ambiente) {
        this.ambiente = ambiente;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public LocalDateTime getDescargadoEn() {
        return descargadoEn;
    }

    public void setDescargadoEn(LocalDateTime descargadoEn) {
        this.descargadoEn = descargadoEn;
    }
}
