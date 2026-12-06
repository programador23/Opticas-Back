package cl.opticas.api.correlativos;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/**
 * Clave del correlativo: una secuencia por sucursal y tipo de documento.
 * Cada local lleva su propia numeracion de folios y ordenes.
 */
@Embeddable
public class CorrelativoId implements Serializable {

    @Column(name = "sucursal_id")
    private Long sucursalId;

    @Column(name = "tipo", length = 30)
    private String tipo;

    public CorrelativoId() {
    }

    public CorrelativoId(Long sucursalId, String tipo) {
        this.sucursalId = sucursalId;
        this.tipo = tipo;
    }

    public Long getSucursalId() {
        return sucursalId;
    }

    public void setSucursalId(Long sucursalId) {
        this.sucursalId = sucursalId;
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
        return Objects.equals(sucursalId, that.sucursalId) && Objects.equals(tipo, that.tipo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sucursalId, tipo);
    }
}
