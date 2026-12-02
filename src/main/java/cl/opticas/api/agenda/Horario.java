package cl.opticas.api.agenda;

import jakarta.persistence.*;
import java.time.LocalTime;

@Entity
@Table(name = "horarios_agenda")
public class Horario {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profesional_id", nullable = false)
    private Profesional profesional;
    @Column(name = "dia_semana", nullable = false)
    private int diaSemana;
    @Column(nullable = false)
    private LocalTime inicio;
    @Column(nullable = false)
    private LocalTime fin;

    protected Horario() {}
    public Horario(Profesional profesional, int diaSemana, LocalTime inicio, LocalTime fin) {
        this.profesional = profesional;
        this.diaSemana = diaSemana;
        this.inicio = inicio;
        this.fin = fin;
    }
    public int getDiaSemana() { return diaSemana; }
    public LocalTime getInicio() { return inicio; }
    public LocalTime getFin() { return fin; }
}
