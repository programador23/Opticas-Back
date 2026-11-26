package cl.opticas.api.reportes;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.reportes.dto.ReporteMargenesDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ServicioReportes {

    private final OrdenRepositorio ordenRepositorio;
    private final ClienteRepositorio clienteRepositorio;

    public ServicioReportes(OrdenRepositorio ordenRepositorio, ClienteRepositorio clienteRepositorio) {
        this.ordenRepositorio = ordenRepositorio;
        this.clienteRepositorio = clienteRepositorio;
    }

    @Transactional(readOnly = true)
    public ReporteMargenesDto margenes(Long opticaId, LocalDate desde, LocalDate hasta) {
        LocalDate inicio = desde == null ? LocalDate.now().withDayOfMonth(1) : desde;
        LocalDate termino = hasta == null ? LocalDate.now() : hasta;

        List<Orden> ordenes = ordenRepositorio.ventasDelRango(opticaId,
                inicio.atStartOfDay(), termino.plusDays(1).atStartOfDay());

        Map<Long, Cliente> clientes = clienteRepositorio.findAllById(
                        ordenes.stream().map(Orden::getClienteId).distinct().toList())
                .stream().collect(Collectors.toMap(Cliente::getId, Function.identity()));

        List<ReporteMargenesDto.LineaMargenDto> lineas = ordenes.stream()
                .map(orden -> {
                    long venta = orden.getTotalClp();
                    long costo = orden.getCostoTotalClp();
                    long utilidad = venta - costo;
                    Cliente cliente = clientes.get(orden.getClienteId());
                    return new ReporteMargenesDto.LineaMargenDto(
                            orden.getId(),
                            orden.getNumeroOrden(),
                            cliente == null ? null : cliente.getNombreCompleto(),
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
}
