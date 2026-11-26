package cl.opticas.api.comun;

import java.util.List;

/** Envoltura de paginacion usada por los endpoints de listado. */
public record Pagina<T>(
        List<T> contenido,
        int pagina,
        int tamano,
        long totalElementos,
        int totalPaginas
) {
    public static <T> Pagina<T> de(org.springframework.data.domain.Page<T> page) {
        return new Pagina<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
