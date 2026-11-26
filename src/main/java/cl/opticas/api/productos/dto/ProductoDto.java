package cl.opticas.api.productos.dto;

import cl.opticas.api.productos.Producto;

public record ProductoDto(
        Long id,
        String sku,
        String tipo,
        String marca,
        String modelo,
        String color,
        String material,
        String tipoCristal,
        String tratamientos,
        String descripcion,
        long precioVentaClp,
        long costoClp,
        int stockActual,
        int stockMinimo,
        boolean stockBajo,
        boolean activo
) {
    public static ProductoDto de(Producto producto) {
        return new ProductoDto(
                producto.getId(),
                producto.getSku(),
                producto.getTipo(),
                producto.getMarca(),
                producto.getModelo(),
                producto.getColor(),
                producto.getMaterial(),
                producto.getTipoCristal(),
                producto.getTratamientos(),
                producto.descripcion(),
                producto.getPrecioVentaClp(),
                producto.getCostoClp(),
                producto.getStockActual(),
                producto.getStockMinimo(),
                producto.getStockActual() <= producto.getStockMinimo(),
                producto.isActivo()
        );
    }
}
