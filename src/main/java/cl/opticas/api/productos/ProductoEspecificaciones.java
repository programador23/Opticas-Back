package cl.opticas.api.productos;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/** Filtros del inventario construidos dinamicamente. */
public final class ProductoEspecificaciones {

    private ProductoEspecificaciones() {
    }

    public static Specification<Producto> deOptica(Long opticaId, Long sucursalId,
                                                   String tipo, String texto) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.equal(root.get("opticaId"), opticaId));
            if (sucursalId != null) {
                condiciones.add(cb.equal(root.get("sucursalId"), sucursalId));
            }
            if (tipo != null && !tipo.isBlank()) {
                condiciones.add(cb.equal(root.get("tipo"), tipo));
            }
            if (texto != null && !texto.isBlank()) {
                String patron = "%" + texto.trim().toLowerCase() + "%";
                condiciones.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("marca"), "")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("modelo"), "")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("sku"), "")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("tratamientos"), "")), patron)
                ));
            }
            query.orderBy(cb.asc(root.get("tipo")), cb.asc(root.get("marca")), cb.asc(root.get("modelo")));
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
    }
}
