package cl.opticas.api.productos;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.Pagina;
import cl.opticas.api.comun.TipoProducto;
import cl.opticas.api.productos.dto.ProductoDto;
import cl.opticas.api.productos.dto.SolicitudProducto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ServicioProductos {

    private final ProductoRepositorio productoRepositorio;

    public ServicioProductos(ProductoRepositorio productoRepositorio) {
        this.productoRepositorio = productoRepositorio;
    }

    @Transactional(readOnly = true)
    public Pagina<ProductoDto> buscar(Long opticaId, Long sucursalId, String tipo, String texto,
                                      int pagina, int tamano) {
        Pageable pageable = PageRequest.of(pagina, tamano);
        Page<Producto> resultado = productoRepositorio.findAll(
                ProductoEspecificaciones.deOptica(opticaId, sucursalId, normalizarTipo(tipo),
                        texto == null || texto.isBlank() ? null : texto.trim()), pageable);
        return new Pagina<>(
                resultado.getContent().stream().map(ProductoDto::de).toList(),
                resultado.getNumber(),
                resultado.getSize(),
                resultado.getTotalElements(),
                resultado.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public List<ProductoDto> disponibles(Long opticaId, Long sucursalId, String tipo) {
        return productoRepositorio
                .findByOpticaIdAndSucursalIdAndTipoAndActivoTrueOrderByMarcaAscModeloAsc(
                        opticaId, sucursalId, normalizarTipo(tipo))
                .stream().map(ProductoDto::de).toList();
    }

    @Transactional(readOnly = true)
    public List<ProductoDto> conStockBajo(Long opticaId, Long sucursalId) {
        return productoRepositorio.conStockBajo(opticaId, sucursalId)
                .stream().map(ProductoDto::de).toList();
    }

    @Transactional(readOnly = true)
    public ProductoDto obtener(Long id, Long opticaId) {
        return ProductoDto.de(entidad(id, opticaId));
    }

    @Transactional
    public ProductoDto crear(Long opticaId, Long sucursalId, SolicitudProducto solicitud) {
        Producto producto = new Producto();
        producto.setOpticaId(opticaId);
        producto.setSucursalId(sucursalId);
        aplicar(producto, solicitud);
        return ProductoDto.de(productoRepositorio.save(producto));
    }

    @Transactional
    public ProductoDto actualizar(Long id, Long opticaId, SolicitudProducto solicitud) {
        Producto producto = entidad(id, opticaId);
        aplicar(producto, solicitud);
        return ProductoDto.de(productoRepositorio.save(producto));
    }

    private void aplicar(Producto producto, SolicitudProducto solicitud) {
        producto.setSku(limpiar(solicitud.sku()));
        producto.setTipo(solicitud.tipo().name());
        producto.setMarca(limpiar(solicitud.marca()));
        producto.setModelo(limpiar(solicitud.modelo()));
        producto.setColor(limpiar(solicitud.color()));
        producto.setMaterial(limpiar(solicitud.material()));
        producto.setTipoCristal(limpiar(solicitud.tipoCristal()));
        producto.setTratamientos(limpiar(solicitud.tratamientos()));
        producto.setPrecioVentaClp(solicitud.precioVentaClp());
        producto.setCostoClp(solicitud.costoClp());
        producto.setStockActual(solicitud.stockActual());
        producto.setStockMinimo(solicitud.stockMinimo());
        producto.setActivo(solicitud.activo());
    }

    private Producto entidad(Long id, Long opticaId) {
        return productoRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Producto no encontrado"));
    }

    private String normalizarTipo(String tipo) {
        if (tipo == null || tipo.isBlank()) {
            return null;
        }
        try {
            return TipoProducto.valueOf(tipo.trim().toUpperCase()).name();
        } catch (IllegalArgumentException ex) {
            throw ApiException.solicitudInvalida("Tipo de producto invalido: " + tipo);
        }
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
