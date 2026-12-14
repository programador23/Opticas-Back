package cl.opticas.api.dte.dto;

/**
 * Cambio parcial de los interruptores tributarios de la optica.
 *
 * <p>Los campos nulos no se modifican. Va separado de
 * {@link SolicitudDatosTributarios} porque los interruptores se guardan al
 * instante y no dependen de que los datos del emisor esten completos: una
 * optica que aun no configura el SII igual necesita poder apagar el
 * comprobante no fiscal.
 */
public record SolicitudInterruptoresTributarios(
        Boolean boletasHabilitadas,
        Boolean comprobanteHabilitado
) {
}
