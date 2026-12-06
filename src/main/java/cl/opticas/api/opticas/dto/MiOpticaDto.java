package cl.opticas.api.opticas.dto;

/**
 * Configuracion completa de la optica activa, tal como la ve su
 * administrador en "Mi optica".
 */
public record MiOpticaDto(
        Long id,
        String nombre,
        String slug,
        String rutEmpresa,
        String razonSocial,
        String giro,
        String direccion,
        String comuna,
        String region,
        String telefono,
        String emailContacto,
        String sitioWeb,
        String colorMarca,
        String logoHash,
        String pieDocumento,
        String mensajeReceta,
        Integer diasAlertaStock,
        String horaApertura,
        String horaCierre,
        boolean activa
) {
}
