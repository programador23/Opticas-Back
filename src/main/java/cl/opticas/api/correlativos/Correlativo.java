package cl.opticas.api.correlativos;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Secuencia correlativa independiente por optica. Se lee siempre con
 * bloqueo pesimista para garantizar correlatividad estricta sin saltos.
 */
@Entity
@Table(name = "correlativos")
public class Correlativo {

    @EmbeddedId
    private CorrelativoId id;

    @Column(name = "ultimo_folio", nullable = false)
    private long ultimoFolio;

    public CorrelativoId getId() {
        return id;
    }

    public void setId(CorrelativoId id) {
        this.id = id;
    }

    public long getUltimoFolio() {
        return ultimoFolio;
    }

    public void setUltimoFolio(long ultimoFolio) {
        this.ultimoFolio = ultimoFolio;
    }
}
