package cl.opticas.api.productos.dto;

import cl.opticas.api.comun.TipoProducto;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Alta y edicion de inventario (armazones, cristales en stock, accesorios, lentes de sol). */
public record SolicitudProducto(
        @Size(max = 60)
        String sku,

        @NotNull(message = "El tipo de producto es obligatorio")
        TipoProducto tipo,

        @Size(max = 100) String marca,
        @Size(max = 120) String modelo,
        @Size(max = 60) String color,
        @Size(max = 60) String material,
        @Size(max = 40) String tipoCristal,
        @Size(max = 200) String tratamientos,

        @Min(value = 0, message = "El precio no puede ser negativo")
        long precioVentaClp,

        @Min(value = 0, message = "El costo no puede ser negativo")
        long costoClp,

        @Min(value = 0, message = "El stock no puede ser negativo")
        int stockActual,

        @Min(value = 0, message = "El stock minimo no puede ser negativo")
        int stockMinimo,

        boolean activo
) {
}
