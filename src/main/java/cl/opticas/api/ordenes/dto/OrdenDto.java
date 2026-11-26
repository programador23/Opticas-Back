package cl.opticas.api.ordenes.dto;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenItem;
import cl.opticas.api.ordenes.Pago;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record OrdenDto(
        Long id,
        Long numeroOrden,
        Long clienteId,
        String clienteNombre,
        String clienteRut,
        String clienteTelefono,
        Long recetaId,
        Long folioLibro,
        EstadoOrden estado,
        LocalDate fechaPrometida,
        boolean atrasada,
        String observaciones,
        long subtotalClp,
        long descuentoClp,
        long totalClp,
        long abonadoClp,
        long saldoClp,
        long costoTotalClp,
        boolean armazonPropio,
        LocalDateTime creadoEn,
        LocalDateTime entregadoEn,
        List<ItemDto> items,
        List<PagoDto> pagos
) {

    public record ItemDto(
            Long id,
            Long productoId,
            String tipo,
            String descripcion,
            int cantidad,
            long precioUnitarioClp,
            long subtotalClp
    ) {
        public static ItemDto de(OrdenItem item) {
            return new ItemDto(
                    item.getId(),
                    item.getProductoId(),
                    item.getTipo().name(),
                    item.getDescripcion(),
                    item.getCantidad(),
                    item.getPrecioUnitarioClp(),
                    item.subtotal()
            );
        }
    }

    public record PagoDto(
            Long id,
            long montoClp,
            String medioPago,
            String referencia,
            LocalDateTime registradoEn
    ) {
        public static PagoDto de(Pago pago) {
            return new PagoDto(
                    pago.getId(),
                    pago.getMontoClp(),
                    pago.getMedioPago().name(),
                    pago.getReferencia(),
                    pago.getRegistradoEn()
            );
        }
    }

    public static OrdenDto de(Orden orden, Cliente cliente, Long folioLibro,
                              long abonado, List<Pago> pagos) {
        long saldo = Math.max(orden.getTotalClp() - abonado, 0);
        boolean atrasada = orden.getFechaPrometida() != null
                && orden.getEstado() != EstadoOrden.ENTREGADO
                && orden.getEstado() != EstadoOrden.ANULADA
                && orden.getFechaPrometida().isBefore(LocalDate.now());

        return new OrdenDto(
                orden.getId(),
                orden.getNumeroOrden(),
                orden.getClienteId(),
                cliente == null ? null : cliente.getNombreCompleto(),
                cliente == null ? null : cliente.getRut(),
                cliente == null ? null : cliente.getTelefonoWhatsapp(),
                orden.getRecetaId(),
                folioLibro,
                orden.getEstado(),
                orden.getFechaPrometida(),
                atrasada,
                orden.getObservaciones(),
                orden.getSubtotalClp(),
                orden.getDescuentoClp(),
                orden.getTotalClp(),
                abonado,
                saldo,
                orden.getCostoTotalClp(),
                orden.isArmazonPropio(),
                orden.getCreadoEn(),
                orden.getEntregadoEn(),
                orden.getItems().stream().map(ItemDto::de).toList(),
                pagos.stream().map(PagoDto::de).toList()
        );
    }
}
