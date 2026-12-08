package cl.opticas.api.sucursales;

import cl.opticas.api.agenda.CitaRepositorio;
import cl.opticas.api.agenda.ServicioAgenda;
import cl.opticas.api.agenda.ServicioProfesionales;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.correlativos.ServicioCorrelativos;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.PagoRepositorio;
import cl.opticas.api.ordenes.ServicioOrdenes;
import cl.opticas.api.productos.ProductoRepositorio;
import cl.opticas.api.productos.ServicioProductos;
import cl.opticas.api.recetas.RecetaRepositorio;
import cl.opticas.api.recetas.ServicioRecetas;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Los listados de la operacion diaria se acotan a la sucursal elegida: si el
 * administrador cambia de local, el stock, las ordenes y la agenda deben
 * cambiar con el. Sin este filtro el selector de sucursal no tendria efecto.
 */
class FiltroSucursalTest {

    private static final Long OPTICA = 10L;
    private static final Long SUCURSAL = 8L;

    @Test
    void elTableroYElListadoDeOrdenesSeAcotanALaSucursal() {
        OrdenRepositorio ordenes = mock(OrdenRepositorio.class);
        ServicioOrdenes servicio = new ServicioOrdenes(ordenes,
                mock(PagoRepositorio.class),
                mock(ClienteRepositorio.class),
                mock(ProductoRepositorio.class),
                mock(RecetaRepositorio.class),
                mock(ServicioRecetas.class),
                mock(ServicioCorrelativos.class));

        servicio.tablero(OPTICA, SUCURSAL);
        verify(ordenes).activas(OPTICA, SUCURSAL);

        PageRequest pagina = PageRequest.of(0, 20);
        when(ordenes.findAll(any(Specification.class), eq(pagina)))
                .thenReturn(org.springframework.data.domain.Page.empty(pagina));
        servicio.listar(OPTICA, SUCURSAL, null, null, pagina);
        verify(ordenes).findAll(any(Specification.class), eq(pagina));
    }

    @Test
    void laAgendaDelDiaSeAcotaALaSucursal() {
        CitaRepositorio citas = mock(CitaRepositorio.class);
        ServicioAgenda agenda = new ServicioAgenda(citas,
                mock(ServicioProfesionales.class),
                mock(ClienteRepositorio.class),
                mock(RecetaRepositorio.class));

        LocalDate hoy = LocalDate.now();
        agenda.delDia(OPTICA, SUCURSAL, hoy, null);

        verify(citas).delRango(eq(OPTICA), eq(SUCURSAL),
                eq(hoy.atStartOfDay()), eq(hoy.plusDays(1).atStartOfDay()));
    }

    @Test
    void elStockBajoSeAcotaALaSucursal() {
        ProductoRepositorio productos = mock(ProductoRepositorio.class);
        ServicioProductos servicio = new ServicioProductos(productos);

        servicio.conStockBajo(OPTICA, SUCURSAL);

        verify(productos).conStockBajo(OPTICA, SUCURSAL);
    }
}
