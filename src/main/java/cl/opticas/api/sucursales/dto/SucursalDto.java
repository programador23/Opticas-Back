package cl.opticas.api.sucursales.dto;

import cl.opticas.api.sucursales.Sucursal;

public record SucursalDto(
        Long id,
        Long opticaId,
        String nombre,
        String direccion,
        String comuna,
        String telefono,
        boolean esMatriz,
        boolean activa
) {
    public static SucursalDto de(Sucursal sucursal) {
        return new SucursalDto(
                sucursal.getId(),
                sucursal.getOpticaId(),
                sucursal.getNombre(),
                sucursal.getDireccion(),
                sucursal.getComuna(),
                sucursal.getTelefono(),
                sucursal.isEsMatriz(),
                sucursal.isActiva()
        );
    }
}
