package cl.opticas.api.reportes;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenItem;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.reportes.dto.ReporteMargenesDto;
import cl.opticas.api.reportes.dto.ReporteMensualDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ServicioReportes {

    private static final long MAXIMO_SEGURO = 9_007_199_254_740_991L;
    private final OrdenRepositorio ordenRepositorio;
    private final ClienteRepositorio clienteRepositorio;

    public ServicioReportes(OrdenRepositorio ordenRepositorio, ClienteRepositorio clienteRepositorio) {
        this.ordenRepositorio = ordenRepositorio;
        this.clienteRepositorio = clienteRepositorio;
    }

    @Transactional(readOnly = true)
    public ReporteMargenesDto margenes(Long opticaId, Long sucursalId, LocalDate desde, LocalDate hasta) {
        LocalDate inicio = desde == null ? LocalDate.now().withDayOfMonth(1) : desde;
        LocalDate termino = hasta == null ? LocalDate.now() : hasta;

        List<Orden> ordenes = ordenRepositorio.ventasDelRango(opticaId, sucursalId,
                inicio.atStartOfDay(), termino.plusDays(1).atStartOfDay());

        Map<Long, Cliente> clientes = clienteRepositorio.findAllById(
                        ordenes.stream().map(Orden::getClienteId)
                                .filter(java.util.Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Cliente::getId, Function.identity()));

        List<ReporteMargenesDto.LineaMargenDto> lineas = ordenes.stream()
                .map(orden -> {
                    long venta = orden.getTotalClp();
                    long costo = orden.getCostoTotalClp();
                    long utilidad = venta - costo;
                    Cliente cliente = orden.getClienteId() == null
                            ? null : clientes.get(orden.getClienteId());
                    return new ReporteMargenesDto.LineaMargenDto(
                            orden.getId(),
                            orden.getNumeroOrden(),
                            orden.getClienteId() == null
                                    ? "Consumidor final"
                                    : cliente == null ? null : cliente.getNombreCompleto(),
                            orden.getCreadoEn().toLocalDate(),
                            orden.getEstado().name(),
                            venta,
                            costo,
                            utilidad,
                            venta == 0 ? 0 : Math.round(utilidad * 1000.0 / venta) / 10.0
                    );
                })
                .toList();

        long ventas = lineas.stream().mapToLong(ReporteMargenesDto.LineaMargenDto::ventaClp).sum();
        long costos = lineas.stream().mapToLong(ReporteMargenesDto.LineaMargenDto::costoClp).sum();
        long utilidad = ventas - costos;
        double margen = ventas == 0 ? 0 : Math.round(utilidad * 1000.0 / ventas) / 10.0;

        return new ReporteMargenesDto(inicio, termino, ventas, costos, utilidad, margen,
                lineas.size(), lineas);
    }

    @Transactional(readOnly = true)
    public ReporteMensualDto mensual(Long opticaId, Long sucursalId, Integer anio) {
        return mensual(opticaId, sucursalId, anio, YearMonth.now());
    }

    ReporteMensualDto mensual(Long opticaId, Long sucursalId, Integer anio, YearMonth actual) {
        if (anio != null && (anio < 1 || anio > actual.getYear())) {
            throw ApiException.solicitudInvalida("Ingrese un año entre 1 y el año actual");
        }
        YearMonth inicio = anio == null ? actual.minusMonths(11) : YearMonth.of(anio, 1);
        YearMonth fin = anio == null ? actual : YearMonth.of(anio, 12);
        YearMonth comparacion = fin.isAfter(actual) ? actual : fin;
        YearMonth mesAnterior = comparacion.minusMonths(1);
        YearMonth inicioConsulta = mesAnterior.isBefore(inicio) ? mesAnterior : inicio;
        Map<YearMonth, long[]> totales = new HashMap<>();
        for (Orden orden : ordenRepositorio.ventasDelRango(opticaId, sucursalId,
                inicioConsulta.atDay(1).atStartOfDay(), fin.plusMonths(1).atDay(1).atStartOfDay())) {
            long[] total = totales.computeIfAbsent(YearMonth.from(orden.getCreadoEn()), mes -> new long[2]);
            total[0] = Math.addExact(total[0], orden.getTotalClp());
            total[1] = Math.addExact(total[1], orden.getCostoTotalClp());
        }
        List<ReporteMensualDto.MesDto> meses = IntStream.range(0, 12)
                .mapToObj(inicio::plusMonths)
                .map(mes -> {
                    long[] total = totales.getOrDefault(mes, new long[2]);
                    return new ReporteMensualDto.MesDto(mes.toString(), mes.atDay(1), mes.atEndOfMonth(),
                            total[0], total[1], Math.subtractExact(total[0], total[1]));
                }).toList();
        return new ReporteMensualDto(comparacion.toString(), mesAnterior.toString(),
                totales.getOrDefault(mesAnterior, new long[2])[0], meses);
    }

    @Transactional(readOnly = true)
    public CostosOrden costos(Long opticaId, Long ordenId) {
        Orden orden = ordenRepositorio.findByIdAndOpticaId(ordenId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Orden no encontrada"));
        validarOrden(orden);
        return detalleCostos(orden);
    }

    @Transactional
    public CostosOrden actualizarCostos(Long opticaId, Long ordenId, SolicitudCostos solicitud) {
        Orden orden = ordenRepositorio.bloquearPorIdYOptica(ordenId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Orden no encontrada"));
        validarOrden(orden);
        Map<Long, CambioCosto> cambios = new HashMap<>();
        for (CambioCosto cambio : solicitud.items()) {
            if (cambios.put(cambio.id(), cambio) != null)
                throw ApiException.solicitudInvalida("Hay productos duplicados");
        }
        if (cambios.size() != orden.getItems().size())
            throw ApiException.conflicto("El detalle de la orden cambio; vuelva a cargarlo");
        long total = 0;
        for (OrdenItem item : orden.getItems()) {
            CambioCosto cambio = cambios.get(item.getId());
            if (cambio == null || cambio.costoAnteriorClp().longValueExact() != item.getCostoUnitarioClp())
                throw ApiException.conflicto("Los costos cambiaron; vuelva a cargar el detalle");
            if (item.getCantidad() <= 0)
                throw ApiException.conflicto("La orden tiene una cantidad invalida");
            long costo = cambio.costoUnitarioClp().longValueExact();
            if (costo > (MAXIMO_SEGURO - total) / item.getCantidad())
                throw ApiException.solicitudInvalida("El costo total excede el limite permitido");
            total += costo * item.getCantidad();
        }
        for (OrdenItem item : orden.getItems())
            item.setCostoUnitarioClp(cambios.get(item.getId()).costoUnitarioClp().longValueExact());
        orden.setCostoTotalClp(total);
        orden.setActualizadoEn(LocalDateTime.now());
        ordenRepositorio.save(orden);
        return detalleCostos(orden);
    }

    private void validarOrden(Orden orden) {
        if (orden.getEstado() == EstadoOrden.COTIZACION || orden.getEstado() == EstadoOrden.ANULADA)
            throw ApiException.solicitudInvalida("Solo se pueden editar costos de ordenes facturadas");
    }

    private CostosOrden detalleCostos(Orden orden) {
        return new CostosOrden(orden.getId(), orden.getNumeroOrden(), orden.getItems().stream()
                .map(item -> new ItemCosto(item.getId(), item.getDescripcion(), item.getCantidad(),
                        item.getCostoUnitarioClp())).toList());
    }

    public record CostosOrden(Long ordenId, Long numeroOrden, List<ItemCosto> items) {}
    public record ItemCosto(Long id, String descripcion, int cantidad, long costoUnitarioClp) {}
    public record SolicitudCostos(@NotEmpty List<@NotNull @Valid CambioCosto> items) {}
    public record CambioCosto(@NotNull @Positive Long id,
                              @NotNull @Min(0) @Max(MAXIMO_SEGURO) @Digits(integer = 16, fraction = 0)
                              BigDecimal costoAnteriorClp,
                              @NotNull @Min(0) @Max(MAXIMO_SEGURO) @Digits(integer = 16, fraction = 0)
                              BigDecimal costoUnitarioClp) {}
}
