package cl.opticas.api.opticas.dto;

import cl.opticas.api.opticas.Optica;
import cl.opticas.api.suscripciones.dto.SuscripcionDto;

import java.time.LocalDateTime;

public record OpticaDto(
        Long id,
        String nombre,
        String rutEmpresa,
        String rutEmpresaFormateado,
        String direccion,
        String comuna,
        String telefono,
        boolean activa,
        String colorMarca,
        boolean tieneLogo,
        String logoHash,
        LocalDateTime creadoEn,
        SuscripcionDto suscripcion
) {
    public static OpticaDto de(Optica optica, String rutFormateado) {
        return de(optica, rutFormateado, null);
    }

    public static OpticaDto de(Optica optica, String rutFormateado, SuscripcionDto suscripcion) {
        return new OpticaDto(
                optica.getId(),
                optica.getNombre(),
                optica.getRutEmpresa(),
                rutFormateado,
                optica.getDireccion(),
                optica.getComuna(),
                optica.getTelefono(),
                optica.isActiva(),
                optica.getColorMarca(),
                optica.tieneLogo(),
                optica.getLogoHash(),
                optica.getCreadoEn(),
                suscripcion
        );
    }
}
