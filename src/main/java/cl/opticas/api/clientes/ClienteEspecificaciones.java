package cl.opticas.api.clientes;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/** Filtros del buscador de clientes construidos dinamicamente. */
public final class ClienteEspecificaciones {

    private ClienteEspecificaciones() {
    }

    public static Specification<Cliente> deOptica(Long opticaId, String texto) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.equal(root.get("opticaId"), opticaId));
            if (texto != null && !texto.isBlank()) {
                String patron = "%" + texto.trim().toLowerCase() + "%";
                condiciones.add(cb.or(
                        cb.like(cb.lower(root.get("nombreCompleto")), patron),
                        cb.like(cb.lower(root.get("rut")), patron)
                ));
            }
            query.orderBy(cb.asc(root.get("nombreCompleto")));
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
    }
}
