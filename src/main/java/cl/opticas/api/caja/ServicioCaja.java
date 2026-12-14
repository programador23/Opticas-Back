package cl.opticas.api.caja;

import cl.opticas.api.caja.dto.ResumenCajaDto;
import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.MedioPago;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.Pago;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ServicioCaja {

    private final PagoRepositorio pagoRepositorio;
    private final OrdenRepositorio ordenRepositorio;
    private final ClienteRepositorio clienteRepositorio;

    public ServicioCaja(PagoRepositorio pagoRepositorio,
                        OrdenRepositorio ordenRepositorio,
                        ClienteRepositorio clienteRepositorio) {
        this.pagoRepositorio = pagoRepositorio;
        this.ordenRepositorio = ordenRepositorio;
        this.clienteRepositorio = clienteRepositorio;
    }

    @Transactional(readOnly = true)
    public ResumenCajaDto resumen(Long opticaId, Long sucursalId, LocalDate desde, LocalDate hasta) {
        LocalDate inicio = desde == null ? LocalDate.now() : desde;
        LocalDate termino = hasta == null ? inicio : hasta;
        if (termino.isBefore(inicio)) {
            LocalDate intercambio = inicio;
            inicio = termino;
            termino = intercambio;
        }

        List<Pago> pagos = pagoRepositorio.delRango(opticaId, sucursalId,
                inicio.atStartOfDay(), termino.plusDays(1).atStartOfDay());

        Map<Long, Orden> ordenes = ordenRepositorio.findAllById(
                        pagos.stream().map(Pago::getOrdenId).distinct().toList())
                .stream().collect(Collectors.toMap(Orden::getId, Function.identity()));
        Map<Long, Cliente> clientes = clienteRepositorio.findAllById(
                        ordenes.values().stream().map(Orden::getClienteId)
                                .filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Cliente::getId, Function.identity()));

        long efectivo = sumar(pagos, MedioPago.EFECTIVO);
        long tarjeta = sumar(pagos, MedioPago.TARJETA);
        long transferencia = sumar(pagos, MedioPago.TRANSFERENCIA);

        List<ResumenCajaDto.DiaDto> dias = pagos.stream()
                .collect(Collectors.groupingBy(pago -> pago.getRegistradoEn().toLocalDate()))
                .entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entrada -> {
                    List<Pago> delDia = entrada.getValue();
                    long efectivoDia = sumar(delDia, MedioPago.EFECTIVO);
                    long tarjetaDia = sumar(delDia, MedioPago.TARJETA);
                    long transferenciaDia = sumar(delDia, MedioPago.TRANSFERENCIA);
                    return new ResumenCajaDto.DiaDto(
                            entrada.getKey(),
                            efectivoDia,
                            tarjetaDia,
                            transferenciaDia,
                            efectivoDia + tarjetaDia + transferenciaDia,
                            delDia.size());
                })
                .toList();

        List<ResumenCajaDto.MovimientoDto> movimientos = pagos.stream()
                .map(pago -> {
                    Orden orden = ordenes.get(pago.getOrdenId());
                    Cliente cliente = orden == null || orden.getClienteId() == null
                            ? null : clientes.get(orden.getClienteId());
                    return new ResumenCajaDto.MovimientoDto(
                            pago.getId(),
                            pago.getOrdenId(),
                            orden == null ? null : orden.getNumeroOrden(),
                            nombreCliente(orden, cliente),
                            pago.getMontoClp(),
                            pago.getMedioPago().name(),
                            pago.getReferencia(),
                            pago.getRegistradoEn()
                    );
                })
                .toList();

        List<ResumenCajaDto.SaldoPendienteDto> saldos = ordenRepositorio
                .conSaldoPendiente(opticaId, sucursalId).stream()
                .map(orden -> {
                    long abonado = ordenRepositorio.totalPagado(orden.getId());
                    Cliente cliente = orden.getClienteId() == null
                            ? null : clientes.get(orden.getClienteId());
                    if (cliente == null && orden.getClienteId() != null) {
                        cliente = clienteRepositorio.findById(orden.getClienteId()).orElse(null);
                    }
                    return new ResumenCajaDto.SaldoPendienteDto(
                            orden.getId(),
                            orden.getNumeroOrden(),
                            nombreCliente(orden, cliente),
                            orden.getTotalClp(),
                            abonado,
                            orden.getTotalClp() - abonado,
                            orden.getEstado().name(),
                            orden.getFechaPrometida()
                    );
                })
                .toList();

        return new ResumenCajaDto(inicio, termino, efectivo, tarjeta, transferencia,
                efectivo + tarjeta + transferencia, pagos.size(), dias, movimientos, saldos);
    }

    /** Nombre a mostrar: las ventas sin cliente son a consumidor final. */
    private static String nombreCliente(Orden orden, Cliente cliente) {
        if (cliente != null) {
            return cliente.getNombreCompleto();
        }
        return orden != null && orden.getClienteId() == null ? "Consumidor final" : null;
    }

    private long sumar(List<Pago> pagos, MedioPago medio) {
        return pagos.stream()
                .filter(pago -> pago.getMedioPago() == medio)
                .mapToLong(Pago::getMontoClp)
                .sum();
    }
}
