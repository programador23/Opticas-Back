package cl.opticas.api.recetas.dto;

/** Filtros del Libro de Recetas MINSAL. */
public record FiltroLibroRecetas(
        Long folio,
        String texto,
        String estado,
        java.time.LocalDate desde,
        java.time.LocalDate hasta
) {
    public boolean tieneFiltros() {
        return folio != null
                || (texto != null && !texto.isBlank())
                || (estado != null && !estado.isBlank())
                || desde != null
                || hasta != null;
    }
}
