package cl.opticas.api.suscripciones;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Registro de un cambio sobre un plan comercial. Guarda el valor anterior y
 * el nuevo para poder reconstruir como estaba el catalogo en una fecha dada.
 */
@Entity
@Table(name = "plan_historial")
public class PlanHistorial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(nullable = false, length = 40)
    private String campo;

    @Column(name = "valor_anterior", length = 300)
    private String valorAnterior;

    @Column(name = "valor_nuevo", length = 300)
    private String valorNuevo;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn = LocalDateTime.now();

    public static PlanHistorial de(Long planId, String campo, Object anterior, Object nuevo,
                                   Long usuarioId) {
        PlanHistorial registro = new PlanHistorial();
        registro.setPlanId(planId);
        registro.setCampo(campo);
        registro.setValorAnterior(anterior == null ? null : String.valueOf(anterior));
        registro.setValorNuevo(nuevo == null ? null : String.valueOf(nuevo));
        registro.setUsuarioId(usuarioId);
        return registro;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public String getCampo() {
        return campo;
    }

    public void setCampo(String campo) {
        this.campo = campo;
    }

    public String getValorAnterior() {
        return valorAnterior;
    }

    public void setValorAnterior(String valorAnterior) {
        this.valorAnterior = valorAnterior;
    }

    public String getValorNuevo() {
        return valorNuevo;
    }

    public void setValorNuevo(String valorNuevo) {
        this.valorNuevo = valorNuevo;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public LocalDateTime getCreadaEn() {
        return creadaEn;
    }

    public void setCreadaEn(LocalDateTime creadaEn) {
        this.creadaEn = creadaEn;
    }
}
