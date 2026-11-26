package cl.opticas.api.comun;

/** Estado del registro en el Libro de Recetas MINSAL. */
public enum EstadoReceta {
    /** Aun sin folio: la receta esta asociada a una cotizacion. */
    BORRADOR,
    VIGENTE,
    ANULADA
}
