package cl.opticas.api.ordenes;

import cl.opticas.api.comun.EstadoOrden;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/** Filtros del listado de ordenes. */
public final class OrdenEspecificaciones {

    private OrdenEspecificaciones() {
    }

    public static Specification<Orden> deOptica(Long opticaId, Long sucursalId,
                                                EstadoOrden estado, String texto) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.equal(root.get("opticaId"), opticaId));
            if (sucursalId != null) {
                condiciones.add(cb.equal(root.get("sucursalId"), sucursalId));
            }
            if (estado != null) {
                condiciones.add(cb.equal(root.get("estado"), estado));
            }
            if (texto != null && !texto.isBlank()) {
                String patron = "%" + texto.trim().toLowerCase() + "%";
                condiciones.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("observaciones"), "")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("clienteNombre"), "")), patron)
                ));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
    }
}
