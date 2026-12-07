package cl.opticas.api.dte;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Certificado digital del emisor (.pfx) y su clave, ambos cifrados con
 * AES-GCM. Son credenciales del SII: nunca se devuelven al frontend ni se
 * registran en logs.
 */
@Entity
@Table(name = "certificados_emisor")
public class CertificadoEmisor {

    @Id
    @Column(name = "optica_id")
    private Long opticaId;

    @Column(name = "archivo_cifrado", nullable = false)
    private byte[] archivoCifrado;

    @Column(name = "nombre_archivo", nullable = false, length = 200)
    private String nombreArchivo;

    @Column(name = "clave_cifrada", nullable = false)
    private byte[] claveCifrada;

    @Column(name = "vence_en")
    private LocalDate venceEn;

    @Column(name = "subido_en", nullable = false)
    private LocalDateTime subidoEn = LocalDateTime.now();

    public Long getOpticaId() {
        return opticaId;
    }

    public void setOpticaId(Long opticaId) {
        this.opticaId = opticaId;
    }

    public byte[] getArchivoCifrado() {
        return archivoCifrado;
    }

    public void setArchivoCifrado(byte[] archivoCifrado) {
        this.archivoCifrado = archivoCifrado;
    }

    public String getNombreArchivo() {
        return nombreArchivo;
    }

    public void setNombreArchivo(String nombreArchivo) {
        this.nombreArchivo = nombreArchivo;
    }

    public byte[] getClaveCifrada() {
        return claveCifrada;
    }

    public void setClaveCifrada(byte[] claveCifrada) {
        this.claveCifrada = claveCifrada;
    }

    public LocalDate getVenceEn() {
        return venceEn;
    }

    public void setVenceEn(LocalDate venceEn) {
        this.venceEn = venceEn;
    }

    public LocalDateTime getSubidoEn() {
        return subidoEn;
    }

    public void setSubidoEn(LocalDateTime subidoEn) {
        this.subidoEn = subidoEn;
    }
}
