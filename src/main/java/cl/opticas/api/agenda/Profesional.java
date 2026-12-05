package cl.opticas.api.agenda;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "profesionales_agenda")
public class Profesional {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "optica_id", nullable = false)
    private Long opticaId;
    @Column(nullable = false, length = 150)
    private String nombre;
    @Column(name = "duracion_minutos", nullable = false)
    private int duracionMinutos;
    @Column(nullable = false)
    private boolean activo;
    /**
     * Usuario que atiende con este profesional. Nulo cuando el profesional es
     * externo: atiende pacientes pero no ingresa al sistema.
     */
    @Column(name = "usuario_id")
    private Long usuarioId;
    @OneToMany(mappedBy = "profesional", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("diaSemana ASC, inicio ASC")
    private List<Horario> horarios = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOpticaId() { return opticaId; }
    public void setOpticaId(Long opticaId) { this.opticaId = opticaId; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public int getDuracionMinutos() { return duracionMinutos; }
    public void setDuracionMinutos(int duracionMinutos) { this.duracionMinutos = duracionMinutos; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }
    public List<Horario> getHorarios() { return horarios; }
}
