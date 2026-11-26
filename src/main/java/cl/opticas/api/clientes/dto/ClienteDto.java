package cl.opticas.api.clientes.dto;

import cl.opticas.api.clientes.Cliente;

import java.time.LocalDateTime;

public record ClienteDto(
        Long id,
        String rut,
        String rutFormateado,
        String nombreCompleto,
        String telefonoWhatsapp,
        String email,
        String notas,
        LocalDateTime creadoEn
) {
    public static ClienteDto de(Cliente cliente, String rutFormateado) {
        return new ClienteDto(
                cliente.getId(),
                cliente.getRut(),
                rutFormateado,
                cliente.getNombreCompleto(),
                cliente.getTelefonoWhatsapp(),
                cliente.getEmail(),
                cliente.getNotas(),
                cliente.getCreadoEn()
        );
    }
}
