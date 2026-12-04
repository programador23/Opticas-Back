package cl.opticas.api.recetas.dto;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.recetas.Receta;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Representacion de una receta para pantalla, impresion y exportacion. */
public record RecetaDto(
        Long id,
        Long folioLibro,
        Long clienteId,
        Long atencionId,
        String clienteNombre,
        String clienteRut,
        String clienteTelefono,
        LocalDate fechaEmision,
        LocalDate fechaDespacho,
        String profesionalNombre,
        String profesionalRut,
        String tipoUso,
        BigDecimal odEsfera,
        BigDecimal odCilindro,
        Integer odEje,
        BigDecimal odAdicion,
        BigDecimal odDp,
        BigDecimal odAltura,
        BigDecimal oiEsfera,
        BigDecimal oiCilindro,
        Integer oiEje,
        BigDecimal oiAdicion,
        BigDecimal oiDp,
        BigDecimal oiAltura,
        String estado,
        String motivoAnulacion,
        LocalDateTime anuladaEn,
        LocalDateTime creadoEn
) {

    public static RecetaDto de(Receta receta, Cliente cliente) {
        return new RecetaDto(
                receta.getId(),
                receta.getFolioLibro(),
                receta.getClienteId(),
                receta.getAtencionId(),
                cliente == null ? null : cliente.getNombreCompleto(),
                cliente == null ? null : cliente.getRut(),
                cliente == null ? null : cliente.getTelefonoWhatsapp(),
                receta.getFechaEmision(),
                receta.getFechaDespacho(),
                receta.getProfesionalNombre(),
                receta.getProfesionalRut(),
                receta.getTipoUso(),
                receta.getOdEsfera(),
                receta.getOdCilindro(),
                receta.getOdEje(),
                receta.getOdAdicion(),
                receta.getOdDp(),
                receta.getOdAltura(),
                receta.getOiEsfera(),
                receta.getOiCilindro(),
                receta.getOiEje(),
                receta.getOiAdicion(),
                receta.getOiDp(),
                receta.getOiAltura(),
                receta.getEstado(),
                receta.getMotivoAnulacion(),
                receta.getAnuladaEn(),
                receta.getCreadoEn()
        );
    }
}
