package cl.opticas.api.ordenes;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.comun.EstadoReceta;
import cl.opticas.api.comun.MedioPago;
import cl.opticas.api.comun.TipoCorrelativo;
import cl.opticas.api.comun.TipoItemOrden;
import cl.opticas.api.correlativos.ServicioCorrelativos;
import cl.opticas.api.ordenes.dto.OrdenDto;
import cl.opticas.api.ordenes.dto.SolicitudOrden;
import cl.opticas.api.productos.Producto;
import cl.opticas.api.productos.ProductoRepositorio;
import cl.opticas.api.recetas.Receta;
import cl.opticas.api.recetas.RecetaRepositorio;
import cl.opticas.api.recetas.ServicioRecetas;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ServicioOrdenes {

    private final OrdenRepositorio ordenRepositorio;
    private final PagoRepositorio pagoRepositorio;
    private final ClienteRepositorio clienteRepositorio;
    private final ProductoRepositorio productoRepositorio;
    private final RecetaRepositorio recetaRepositorio;
    private final ServicioRecetas servicioRecetas;
    private final ServicioCorrelativos servicioCorrelativos;

    public ServicioOrdenes(OrdenRepositorio ordenRepositorio,
                           PagoRepositorio pagoRepositorio,
                           ClienteRepositorio clienteRepositorio,
                           ProductoRepositorio productoRepositorio,
                           RecetaRepositorio recetaRepositorio,
                           ServicioRecetas servicioRecetas,
                           ServicioCorrelativos servicioCorrelativos) {
        this.ordenRepositorio = ordenRepositorio;
        this.pagoRepositorio = pagoRepositorio;
        this.clienteRepositorio = clienteRepositorio;
        this.productoRepositorio = productoRepositorio;
        this.recetaRepositorio = recetaRepositorio;
        this.servicioRecetas = servicioRecetas;
        this.servicioCorrelativos = servicioCorrelativos;
    }

    /**
     * Cotizacion: crea la orden en estado COTIZACION sin descontar stock ni
     * consumir folio del Libro de Recetas. La receta queda en BORRADOR.
     */
    @Transactional
    public OrdenDto cotizar(Long opticaId, Long sucursalId, Long usuarioId, SolicitudOrden solicitud) {
        Cliente cliente = resolverCliente(opticaId, solicitud);
        Receta receta = resolverReceta(EstadoReceta.BORRADOR, opticaId, solicitud);

        Orden orden = new Orden();
        orden.setOpticaId(opticaId);
        orden.setSucursalId(sucursalId);
        orden.setNumeroOrden(servicioCorrelativos.siguiente(sucursalId, TipoCorrelativo.NUMERO_ORDEN));
        orden.setClienteId(cliente == null ? null : cliente.getId());
        orden.setRecetaId(receta == null ? null : receta.getId());
        orden.setEstado(EstadoOrden.COTIZACION);
        orden.setFechaPrometida(solicitud.fechaPrometida());
        orden.setObservaciones(solicitud.observaciones());
        orden.setArmazonPropio(solicitud.armazonPropio());
        orden.setCreadoPor(usuarioId);
        cargarItems(orden, opticaId, solicitud, false);
        ordenRepositorio.save(orden);

        List<Pago> pagos = registrarPagos(orden, opticaId, usuarioId, solicitud.pagos(), false);
        return construirDto(orden, cliente, pagos);
    }

    /**
     * Confirmacion de venta: en una sola transaccion asigna folio MINSAL,
     * crea/actualiza la OT, descuenta stock y registra el abono inicial.
     */
    @Transactional
    public OrdenDto confirmar(Long opticaId, Long sucursalId, Long usuarioId, SolicitudOrden solicitud) {
        Cliente cliente = resolverCliente(opticaId, solicitud);
        Receta receta = resolverReceta(EstadoReceta.VIGENTE, opticaId, solicitud);

        Orden orden = new Orden();
        orden.setOpticaId(opticaId);
        orden.setSucursalId(sucursalId);
        orden.setNumeroOrden(servicioCorrelativos.siguiente(sucursalId, TipoCorrelativo.NUMERO_ORDEN));
        orden.setClienteId(cliente == null ? null : cliente.getId());
        orden.setRecetaId(receta == null ? null : receta.getId());
        orden.setEstado(EstadoOrden.EN_LABORATORIO);
        orden.setFechaPrometida(solicitud.fechaPrometida());
        orden.setObservaciones(solicitud.observaciones());
        orden.setArmazonPropio(solicitud.armazonPropio());
        orden.setCreadoPor(usuarioId);
        cargarItems(orden, opticaId, solicitud, true);

        if (receta != null && EstadoReceta.BORRADOR.name().equals(receta.getEstado())) {
            long folio = servicioCorrelativos.siguiente(sucursalId, TipoCorrelativo.FOLIO_LIBRO);
            servicioRecetas.asignarFolio(receta, folio, LocalDate.now());
        }

        ordenRepositorio.save(orden);
        List<Pago> pagos = registrarPagos(orden, opticaId, usuarioId, solicitud.pagos(), false);

        // Venta directa (solo lentes de sol, accesorios o servicios, sin receta):
        // no hay trabajo de laboratorio ni biselado, asi que no pasa por el
        // taller. Si se pago todo queda entregada en el acto; si queda saldo,
        // queda lista para entrega para cobrarla y entregarla desde el taller.
        // Con receta (lentes graduados) sigue el flujo normal de laboratorio.
        if (!requiereReceta(solicitud) && receta == null) {
            long abonado = pagos.stream().mapToLong(Pago::getMontoClp).sum();
            if (abonado >= orden.getTotalClp()) {
                orden.setEstado(EstadoOrden.ENTREGADO);
                orden.setEntregadoEn(LocalDateTime.now());
            } else {
                orden.setEstado(EstadoOrden.LISTO_PARA_ENTREGA);
            }
            orden.setActualizadoEn(LocalDateTime.now());
            ordenRepositorio.save(orden);
        }
        return construirDto(orden, cliente, pagos);
    }

    @Transactional(readOnly = true)
    public OrdenDto obtener(Long id, Long opticaId) {
        Orden orden = ordenRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Orden no encontrada"));
        Cliente cliente = clienteDe(orden);
        List<Pago> pagos = pagoRepositorio.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(orden.getId());
        return construirDto(orden, cliente, pagos);
    }

    /** Cliente de la orden, o null si la venta es a consumidor final. */
    private Cliente clienteDe(Orden orden) {
        return orden.getClienteId() == null
                ? null
                : clienteRepositorio.findById(orden.getClienteId()).orElse(null);
    }

    @Transactional(readOnly = true)
    public Page<OrdenDto> listar(Long opticaId, Long sucursalId, EstadoOrden estado, String texto,
                                 Pageable pageable) {
        Page<Orden> pagina = ordenRepositorio.findAll(
                OrdenEspecificaciones.deOptica(opticaId, sucursalId, estado,
                        texto == null || texto.isBlank() ? null : texto.trim()), pageable);
        return mapearPagina(pagina);
    }

    /** Tablero de taller: ordenes activas agrupables por estado. */
    @Transactional(readOnly = true)
    public List<OrdenDto> tablero(Long opticaId, Long sucursalId) {
        return mapear(ordenRepositorio.activas(opticaId, sucursalId));
    }

    /**
     * Ventas y abonos: todas las ordenes confirmadas, con su estado de pago.
     *
     * <p>Es la vista de cobranza y de historico. {@code soloConSaldo} deja
     * unicamente las que aun esperan pago.
     */
    @Transactional(readOnly = true)
    public Page<OrdenDto> ventas(Long opticaId, Long sucursalId, String texto,
                                 boolean soloConSaldo, Pageable pageable) {
        String limpio = texto == null || texto.isBlank() ? null : texto.trim();
        return mapearPagina(ordenRepositorio.ventasConFiltros(
                opticaId, sucursalId, limpio, soloConSaldo, pageable));
    }

    /**
     * Elimina las cotizaciones vencidas. Una cotizacion es una oferta de
     * precio: si el cliente no volvio en 24 horas, los precios ya no sirven y
     * solo ensucian el tablero.
     *
     * <p>Solo borra cotizaciones sin pagos: si alguien abono algo, la orden es
     * una venta en curso y se conserva.
     *
     * @return cuantas se eliminaron
     */
    @Transactional
    public int eliminarCotizacionesVencidas(int horasVigencia) {
        LocalDateTime limite = LocalDateTime.now().minusHours(horasVigencia);
        List<Orden> vencidas = ordenRepositorio.cotizacionesVencidas(limite);
        int eliminadas = 0;
        for (Orden orden : vencidas) {
            if (ordenRepositorio.totalPagado(orden.getId()) > 0) {
                continue;
            }
            ordenRepositorio.delete(orden);
            eliminadas++;
        }
        return eliminadas;
    }

    /** Cambia el estado de taller validando saldo cero antes de ENTREGADO. */
    @Transactional
    public OrdenDto cambiarEstado(Long id, Long opticaId, EstadoOrden nuevoEstado) {
        if (nuevoEstado == null) {
            throw ApiException.solicitudInvalida("Debe indicar el nuevo estado");
        }
        Orden orden = ordenRepositorio.bloquearPorIdYOptica(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Orden no encontrada"));

        if (orden.getEstado() == EstadoOrden.ANULADA) {
            throw ApiException.conflicto("La orden esta anulada");
        }
        if (orden.getEstado() == nuevoEstado) {
            return obtener(id, opticaId);
        }
        if (TransicionesOrden.esFinal(orden.getEstado())) {
            throw ApiException.conflicto(
                    "La orden ya esta " + orden.getEstado().name().toLowerCase()
                            + " y no admite mas cambios");
        }
        if (!TransicionesOrden.esPermitida(orden.getEstado(), nuevoEstado)) {
            throw ApiException.conflicto(
                    "No se puede pasar de " + orden.getEstado().name() + " a " + nuevoEstado.name()
                            + ". Los estados permitidos son: "
                            + TransicionesOrden.permitidos(orden.getEstado()));
        }
        if (nuevoEstado == EstadoOrden.ENTREGADO) {
            long saldo = orden.getTotalClp() - ordenRepositorio.totalPagado(orden.getId());
            if (saldo > 0) {
                throw ApiException.conflicto("La orden mantiene un saldo pendiente de $" + saldo
                        + ". Registre el pago antes de entregar.");
            }
            orden.setEntregadoEn(LocalDateTime.now());
        }

        orden.setEstado(nuevoEstado);
        orden.setActualizadoEn(LocalDateTime.now());
        ordenRepositorio.save(orden);

        Cliente cliente = clienteDe(orden);
        List<Pago> pagos = pagoRepositorio.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(orden.getId());
        return construirDto(orden, cliente, pagos);
    }

    /** Registra un abono adicional o el pago final del saldo. */
    @Transactional
    public OrdenDto registrarPago(Long id, Long opticaId, Long usuarioId, SolicitudOrden.PagoSolicitud solicitud) {
        Orden orden = ordenRepositorio.bloquearPorIdYOptica(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Orden no encontrada"));

        if (orden.getEstado() == EstadoOrden.ANULADA) {
            throw ApiException.conflicto("La orden esta anulada");
        }
        if (orden.getEstado() == EstadoOrden.COTIZACION) {
            // Una cotizacion es una oferta de precio: se cobra confirmando la
            // venta en el meson, que asigna folio y descuenta stock.
            throw ApiException.conflicto(
                    "Una cotizacion no se cobra. Confirme la venta desde el meson.");
        }
        if (solicitud == null || solicitud.montoClp() <= 0) {
            throw ApiException.solicitudInvalida("El monto del pago debe ser mayor a cero");
        }

        long abonado = ordenRepositorio.totalPagado(orden.getId());
        long saldo = orden.getTotalClp() - abonado;
        if (saldo <= 0) {
            throw ApiException.conflicto("La orden no mantiene saldo pendiente");
        }
        if (solicitud.montoClp() > saldo) {
            throw ApiException.solicitudInvalida("El monto excede el saldo pendiente de $" + saldo);
        }

        Pago pago = new Pago();
        pago.setOpticaId(opticaId);
        pago.setOrdenId(orden.getId());
        pago.setMontoClp(solicitud.montoClp());
        pago.setMedioPago(solicitud.medioPago());
        pago.setReferencia(solicitud.referencia());
        pago.setRegistradoPor(usuarioId);
        pagoRepositorio.save(pago);

        orden.setActualizadoEn(LocalDateTime.now());
        ordenRepositorio.save(orden);

        Cliente cliente = clienteDe(orden);
        List<Pago> pagos = pagoRepositorio.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(orden.getId());
        return construirDto(orden, cliente, pagos);
    }

    /**
     * Cliente de la venta. Puede ser null solo si la orden no lleva nada que
     * requiera receta: lentes de sol, accesorios o servicios. En ese caso la
     * venta queda a consumidor final.
     */
    private Cliente resolverCliente(Long opticaId, SolicitudOrden solicitud) {
        if (solicitud.clienteId() == null) {
            if (requiereReceta(solicitud)) {
                throw ApiException.solicitudInvalida(
                        "Las ventas con armazon o cristales requieren cliente y receta");
            }
            if (solicitud.recetaId() != null || solicitud.receta() != null) {
                throw ApiException.solicitudInvalida(
                        "Una receta requiere un cliente registrado");
            }
            return null;
        }
        return clienteRepositorio.findByIdAndOpticaId(solicitud.clienteId(), opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado en esta optica"));
    }

    /** Armazon, cristal en stock o cristal de laboratorio exigen receta. */
    private boolean requiereReceta(SolicitudOrden solicitud) {
        if (solicitud.items() == null) {
            return false;
        }
        for (SolicitudOrden.ItemSolicitud item : solicitud.items()) {
            if (item == null) {
                continue;
            }
            TipoItemOrden tipo = parsearTipo(item.tipo());
            if (tipo == TipoItemOrden.ARMAZON
                    || tipo == TipoItemOrden.CRISTAL_STOCK
                    || tipo == TipoItemOrden.CRISTAL_LABORATORIO) {
                return true;
            }
        }
        return false;
    }

    private Receta resolverReceta(EstadoReceta estadoEsperado, Long opticaId, SolicitudOrden solicitud) {
        if (solicitud.recetaId() != null) {
            Receta receta = servicioRecetas.obtenerParaOptica(solicitud.recetaId(), opticaId);
            if (solicitud.clienteId() == null
                    || receta.getClienteId().longValue() != solicitud.clienteId().longValue()) {
                throw ApiException.solicitudInvalida("La receta seleccionada pertenece a otro paciente");
            }
            if (estadoEsperado == EstadoReceta.VIGENTE
                    && EstadoReceta.ANULADA.name().equals(receta.getEstado())) {
                throw ApiException.conflicto("La receta seleccionada esta anulada");
            }
            return receta;
        }
        if (solicitud.receta() != null) {
            if (solicitud.clienteId() == null
                    || !solicitud.clienteId().equals(solicitud.receta().clienteId())) {
                throw ApiException.solicitudInvalida("La receta debe pertenecer al mismo paciente");
            }
            return servicioRecetas.crearBorrador(opticaId, solicitud.receta());
        }
        return null;
    }

    private void cargarItems(Orden orden, Long opticaId, SolicitudOrden solicitud, boolean descontarStock) {
        if (solicitud.items() == null || solicitud.items().isEmpty()) {
            throw ApiException.solicitudInvalida("La orden debe tener al menos un item");
        }

        long subtotal = 0;
        long costo = 0;
        Map<Long, Integer> consumoStock = new HashMap<>();

        for (SolicitudOrden.ItemSolicitud itemSolicitud : solicitud.items()) {
            TipoItemOrden tipo = parsearTipo(itemSolicitud.tipo());
            int cantidad = itemSolicitud.cantidad() == null || itemSolicitud.cantidad() < 1
                    ? 1 : itemSolicitud.cantidad();

            OrdenItem item = new OrdenItem();
            item.setTipo(tipo);
            item.setCantidad(cantidad);

            Producto producto = null;
            if (itemSolicitud.productoId() != null) {
                producto = productoRepositorio.findByIdAndOpticaId(itemSolicitud.productoId(), opticaId)
                        .orElseThrow(() -> ApiException.noEncontrado(
                                "Producto no encontrado en esta optica: " + itemSolicitud.productoId()));
            }

            if (producto != null) {
                item.setProductoId(producto.getId());
                item.setDescripcion(itemSolicitud.descripcion() == null || itemSolicitud.descripcion().isBlank()
                        ? producto.descripcion() : itemSolicitud.descripcion().trim());
                item.setPrecioUnitarioClp(itemSolicitud.precioUnitarioClp() == null
                        ? producto.getPrecioVentaClp() : itemSolicitud.precioUnitarioClp());
                item.setCostoUnitarioClp(itemSolicitud.costoUnitarioClp() == null
                        ? producto.getCostoClp() : itemSolicitud.costoUnitarioClp());
                item.setDescuentaStock(tipo == TipoItemOrden.ARMAZON
                        || tipo == TipoItemOrden.CRISTAL_STOCK
                        || tipo == TipoItemOrden.LENTE_SOL);
                if (item.isDescuentaStock()) {
                    consumoStock.merge(producto.getId(), cantidad, Integer::sum);
                }
            } else {
                if (itemSolicitud.descripcion() == null || itemSolicitud.descripcion().isBlank()) {
                    throw ApiException.solicitudInvalida("Cada item sin producto requiere descripcion");
                }
                if (itemSolicitud.precioUnitarioClp() == null) {
                    throw ApiException.solicitudInvalida("Cada item sin producto requiere precio unitario");
                }
                item.setDescripcion(itemSolicitud.descripcion().trim());
                item.setPrecioUnitarioClp(itemSolicitud.precioUnitarioClp());
                item.setCostoUnitarioClp(itemSolicitud.costoUnitarioClp() == null ? 0 : itemSolicitud.costoUnitarioClp());
                item.setDescuentaStock(false);
            }

            subtotal += item.subtotal();
            costo += item.costoTotal();
            orden.agregarItem(item);
        }

        long descuento = Math.max(solicitud.descuentoClp(), 0);
        if (descuento > subtotal) {
            throw ApiException.solicitudInvalida("El descuento no puede superar el subtotal");
        }

        orden.setSubtotalClp(subtotal);
        orden.setDescuentoClp(descuento);
        orden.setTotalClp(subtotal - descuento);
        orden.setCostoTotalClp(costo);

        if (descontarStock) {
            descontarStock(opticaId, consumoStock);
        }
    }

    private void descontarStock(Long opticaId, Map<Long, Integer> consumo) {
        List<Long> ids = new ArrayList<>(consumo.keySet());
        ids.sort(Long::compareTo);
        for (Long productoId : ids) {
            Producto producto = productoRepositorio.bloquearParaActualizar(productoId, opticaId)
                    .orElseThrow(() -> ApiException.noEncontrado("Producto no encontrado: " + productoId));
            int requerido = consumo.get(productoId);
            if (producto.getStockActual() < requerido) {
                throw ApiException.conflicto("Stock insuficiente para " + producto.descripcion()
                        + " (disponible " + producto.getStockActual() + ", requerido " + requerido + ")");
            }
            producto.setStockActual(producto.getStockActual() - requerido);
            productoRepositorio.save(producto);
        }
    }

    private List<Pago> registrarPagos(Orden orden, Long opticaId, Long usuarioId,
                                      List<SolicitudOrden.PagoSolicitud> solicitudes, boolean exigirSaldoCero) {
        List<Pago> pagos = new ArrayList<>();
        if (solicitudes == null || solicitudes.isEmpty()) {
            return pagos;
        }
        long totalSolicitado = solicitudes.stream().mapToLong(SolicitudOrden.PagoSolicitud::montoClp).sum();
        if (totalSolicitado > orden.getTotalClp()) {
            throw ApiException.solicitudInvalida("Los abonos superan el total de la orden");
        }
        for (SolicitudOrden.PagoSolicitud solicitud : solicitudes) {
            if (solicitud.montoClp() <= 0) {
                throw ApiException.solicitudInvalida("Cada abono debe ser mayor a cero");
            }
            Pago pago = new Pago();
            pago.setOpticaId(opticaId);
            pago.setOrdenId(orden.getId());
            pago.setMontoClp(solicitud.montoClp());
            pago.setMedioPago(solicitud.medioPago() == null ? MedioPago.EFECTIVO : solicitud.medioPago());
            pago.setReferencia(solicitud.referencia());
            pago.setRegistradoPor(usuarioId);
            pagos.add(pagoRepositorio.save(pago));
        }
        return pagos;
    }

    private TipoItemOrden parsearTipo(String tipo) {
        if (tipo == null || tipo.isBlank()) {
            throw ApiException.solicitudInvalida("Cada item requiere un tipo");
        }
        try {
            return TipoItemOrden.valueOf(tipo.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw ApiException.solicitudInvalida("Tipo de item invalido: " + tipo);
        }
    }

    private OrdenDto construirDto(Orden orden, Cliente cliente, List<Pago> pagos) {
        Long folio = orden.getRecetaId() == null ? null
                : recetaRepositorio.findById(orden.getRecetaId()).map(Receta::getFolioLibro).orElse(null);
        return construirDto(orden, cliente, folio, pagos);
    }

    private OrdenDto construirDto(Orden orden, Cliente cliente, Long folio, List<Pago> pagos) {
        long abonado = pagos.stream().mapToLong(Pago::getMontoClp).sum();
        return OrdenDto.de(orden, cliente, folio, abonado, pagos);
    }

    private Map<Long, Long> cargarFolios(List<Orden> ordenes) {
        List<Long> ids = ordenes.stream()
                .map(Orden::getRecetaId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> folios = new HashMap<>();
        for (Receta receta : recetaRepositorio.findAllById(ids)) {
            folios.put(receta.getId(), receta.getFolioLibro());
        }
        return folios;
    }

    private List<OrdenDto> mapear(List<Orden> ordenes) {
        Map<Long, Cliente> clientes = cargarClientes(ordenes);
        Map<Long, Long> folios = cargarFolios(ordenes);
        List<OrdenDto> resultado = new ArrayList<>();
        for (Orden orden : ordenes) {
            List<Pago> pagos = pagoRepositorio
                    .findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(orden.getId());
            Cliente cliente = orden.getClienteId() == null ? null : clientes.get(orden.getClienteId());
            // Map.of() no admite get(null): las ventas sin receta no tienen folio.
            Long folio = orden.getRecetaId() == null ? null : folios.get(orden.getRecetaId());
            resultado.add(construirDto(orden, cliente, folio, pagos));
        }
        return resultado;
    }

    private Page<OrdenDto> mapearPagina(Page<Orden> pagina) {
        List<OrdenDto> contenido = mapear(pagina.getContent());
        return new org.springframework.data.domain.PageImpl<>(contenido, pagina.getPageable(),
                pagina.getTotalElements());
    }

    private Map<Long, Cliente> cargarClientes(List<Orden> ordenes) {
        List<Long> ids = ordenes.stream()
                .map(Orden::getClienteId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        // Las ventas a consumidor final no tienen cliente que cargar.
        if (ids.isEmpty()) {
            return Map.of();
        }
        return clienteRepositorio.findAllById(ids).stream()
                .collect(Collectors.toMap(Cliente::getId, Function.identity()));
    }
}
