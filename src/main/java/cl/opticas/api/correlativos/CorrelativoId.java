package cl.opticas.api.correlativos;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class CorrelativoId implements Serializable {

    @Column(name = "optica_id")
    private Long opticaId;

    @Column(name = "tipo", length = 30)
    private String tipo;

    public CorrelativoId() {
    }

    public CorrelativoId(Long opticaId, String tipo) {
        this.opticaId = opticaId;
        this.tipo = tipo;
    }

    public Long getOpticaId() {
        return opticaId;
    }

    public void setOpticaId(Long opticaId) {
        this.opticaId = opticaId;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (!(otro instanceof CorrelativoId that)) {
            return false;
        }
        return Objects.equals(opticaId, that.opticaId) && tipo == that.tipo;
    }

    @Override
    public int hashCode() {
        return Objects.hash(opticaId, tipo);
    }
}
