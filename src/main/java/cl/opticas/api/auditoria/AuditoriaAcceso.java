package cl.opticas.api.auditoria;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Registro de acceso a datos personales. Es append-only: la base rechaza
 * UPDATE y DELETE mediante un trigger.
 */
@Entity
@Table(name = "auditoria_acceso")
public class AuditoriaAcceso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "optica_id")
    private Long opticaId;

    @Column(name = "optica_nombre", length = 120)
    private String opticaNombre;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "usuario_email", nullable = false, length = 150)
    private String usuarioEmail;

    @Column(name = "usuario_rol", nullable = false, length = 30)
    private String usuarioRol;

    @Column(nullable = false, length = 40)
    private String recurso;

    @Column(name = "recurso_id")
    private Long recursoId;

    @Column(nullable = false, length = 20)
    private String accion;

    @Column(nullable = false, length = 20)
    private String resultado;

    @Column(length = 45)
    private String ip;

    @Column(length = 60)
    private String agente;

    /** SHA-256 del documento firmado, anclado fuera de la fila original. */
    @Column(name = "hash_evidencia", length = 64)
    private String hashEvidencia;

    @Column(name = "ocurrido_en", nullable = false)
    private LocalDateTime ocurridoEn = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public Long getOpticaId() {
        return opticaId;
    }

    public void setOpticaId(Long opticaId) {
        this.opticaId = opticaId;
    }

    public String getOpticaNombre() {
        return opticaNombre;
    }

    public void setOpticaNombre(String opticaNombre) {
        this.opticaNombre = opticaNombre;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public String getUsuarioEmail() {
        return usuarioEmail;
    }

    public void setUsuarioEmail(String usuarioEmail) {
        this.usuarioEmail = usuarioEmail;
    }

    public String getUsuarioRol() {
        return usuarioRol;
    }

    public void setUsuarioRol(String usuarioRol) {
        this.usuarioRol = usuarioRol;
    }

    public String getRecurso() {
        return recurso;
    }

    public void setRecurso(String recurso) {
        this.recurso = recurso;
    }

    public Long getRecursoId() {
        return recursoId;
    }

    public void setRecursoId(Long recursoId) {
        this.recursoId = recursoId;
    }

    public String getAccion() {
        return accion;
    }

    public void setAccion(String accion) {
        this.accion = accion;
    }

    public String getResultado() {
        return resultado;
    }

    public void setResultado(String resultado) {
        this.resultado = resultado;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public String getAgente() {
        return agente;
    }

    public void setAgente(String agente) {
        this.agente = agente;
    }

    public String getHashEvidencia() {
        return hashEvidencia;
    }

    public void setHashEvidencia(String hashEvidencia) {
        this.hashEvidencia = hashEvidencia;
    }

    public LocalDateTime getOcurridoEn() {
        return ocurridoEn;
    }

    public void setOcurridoEn(LocalDateTime ocurridoEn) {
        this.ocurridoEn = ocurridoEn;
    }
}
