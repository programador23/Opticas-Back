package cl.opticas.api.reportes;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.auth.UsuarioPrincipal;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.comun.ManejadorErrores;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenItem;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.reportes.exportacion.ExportadorReporteMargenes;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CostosOrdenTest {
    private final OrdenRepositorio ordenes = mock(OrdenRepositorio.class);
    private final ClienteRepositorio clientes = mock(ClienteRepositorio.class);
    private final ServicioReportes servicio = new ServicioReportes(ordenes, clientes);
    private final ExportadorReporteMargenes exportador = new ExportadorReporteMargenes();
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControladorReportes(
            servicio, exportador, mock(OpticaRepositorio.class), new ContextoOptica(mock(cl.opticas.api.agenda.ProfesionalRepositorio.class), mock(cl.opticas.api.usuarios.UsuarioRepositorio.class), mock(cl.opticas.api.sucursales.SucursalRepositorio.class))))
            .setControllerAdvice(new ManejadorErrores()).build();
    private Orden orden;

    @BeforeEach
    void preparar() {
        autenticar(10L, "ADMIN_OPTICA");
        orden = new Orden();
        orden.setId(1L);
        orden.setOpticaId(10L);
        orden.setNumeroOrden(42L);
        orden.setClienteId(7L);
        orden.setEstado(EstadoOrden.EN_LABORATORIO);
        orden.setTotalClp(10000);
        orden.setCostoTotalClp(2500);
        orden.agregarItem(item(11L, "Armazon", 2, 1000));
        orden.agregarItem(item(12L, "Laboratorio", 1, 500));
        when(ordenes.findByIdAndOpticaId(1L, 10L)).thenReturn(Optional.of(orden));
        when(ordenes.bloquearPorIdYOptica(1L, 10L)).thenReturn(Optional.of(orden));
    }

    @AfterEach
    void limpiarSeguridad() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void guardaCostosPorCantidadYActualizaReporteYExcel() throws Exception {
        mvc.perform(get("/api/reportes/ordenes/1/costos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].cantidad").value(2))
                .andExpect(jsonPath("$.items[0].costoUnitarioClp").value(1000));
        mvc.perform(put("/api/reportes/ordenes/1/costos").contentType(MediaType.APPLICATION_JSON)
                        .content(cambios(1000, 1500, 500, 700)))
                .andExpect(status().isOk());

        assertEquals(3700, orden.getCostoTotalClp());
        assertEquals(1500, orden.getItems().get(0).getCostoUnitarioClp());
        assertEquals(700, orden.getItems().get(1).getCostoUnitarioClp());
        assertEquals(10000, orden.getTotalClp());
        verify(ordenes).save(orden);
        when(ordenes.ventasDelRango(eq(10L), any(), any(), any())).thenReturn(List.of(orden));
        var reporte = servicio.margenes(10L, 2L, LocalDate.now(), LocalDate.now());
        assertEquals(3700, reporte.totalCostosClp());
        assertEquals(6300, reporte.utilidadClp());
        assertEquals(63.0, reporte.margenPorcentaje());
        try (var libro = new XSSFWorkbook(new ByteArrayInputStream(exportador.excel(new Optica(), reporte)))) {
            assertEquals(3700, libro.getSheetAt(0).getRow(6).getCell(5).getNumericCellValue());
            assertEquals(6300, libro.getSheetAt(0).getRow(6).getCell(6).getNumericCellValue());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"items\":[{\"id\":11,\"costoAnteriorClp\":1000,\"costoUnitarioClp\":-1}]}",
            "{\"items\":[{\"id\":11,\"costoAnteriorClp\":1000,\"costoUnitarioClp\":1.5}]}",
            "{\"items\":[{\"id\":11,\"costoAnteriorClp\":1000,\"costoUnitarioClp\":9007199254740992}]}",
            "{\"items\":[]}",
            "{\"items\":[null]}"
    })
    void rechazaDatosInvalidos(String cuerpo) throws Exception {
        mvc.perform(put("/api/reportes/ordenes/1/costos").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isBadRequest());
        verify(ordenes, never()).save(any());
    }

    @Test
    void rechazaDuplicadosItemsAjenosCambiosObsoletosYDesbordamiento() throws Exception {
        String[] invalidos = {
                "{\"items\":[{\"id\":11,\"costoAnteriorClp\":1000,\"costoUnitarioClp\":1},{\"id\":11,\"costoAnteriorClp\":1000,\"costoUnitarioClp\":1}]}",
                "{\"items\":[{\"id\":11,\"costoAnteriorClp\":1000,\"costoUnitarioClp\":1},{\"id\":99,\"costoAnteriorClp\":500,\"costoUnitarioClp\":1}]}",
                cambios(999, 1500, 500, 700),
                cambios(1000, 9007199254740991L, 500, 700)
        };
        int[] estados = {400, 409, 409, 400};
        for (int i = 0; i < invalidos.length; i++) {
            mvc.perform(put("/api/reportes/ordenes/1/costos").contentType(MediaType.APPLICATION_JSON)
                            .content(invalidos[i]))
                    .andExpect(status().is(estados[i]));
        }
        assertEquals(2500, orden.getCostoTotalClp());
        assertEquals(1000, orden.getItems().get(0).getCostoUnitarioClp());
        verify(ordenes, never()).save(any());
    }

    @Test
    void exigeAdministradorYAislaLaOptica() throws Exception {
        autenticar(10L, "VENDEDOR");
        mvc.perform(get("/api/reportes/ordenes/1/costos")).andExpect(status().isForbidden());
        mvc.perform(put("/api/reportes/ordenes/1/costos").contentType(MediaType.APPLICATION_JSON)
                        .content(cambios(1000, 1500, 500, 700)))
                .andExpect(status().isForbidden());
        autenticar(20L, "ADMIN_OPTICA");
        mvc.perform(get("/api/reportes/ordenes/1/costos")).andExpect(status().isNotFound());
        mvc.perform(put("/api/reportes/ordenes/1/costos").contentType(MediaType.APPLICATION_JSON)
                        .content(cambios(1000, 1500, 500, 700)))
                .andExpect(status().isNotFound());
        verify(ordenes, never()).save(any());
    }

    @Test
    void noEditaCotizacionesNiOrdenesAnuladas() throws Exception {
        for (EstadoOrden estado : List.of(EstadoOrden.COTIZACION, EstadoOrden.ANULADA)) {
            orden.setEstado(estado);
            mvc.perform(put("/api/reportes/ordenes/1/costos").contentType(MediaType.APPLICATION_JSON)
                            .content(cambios(1000, 1500, 500, 700)))
                    .andExpect(status().isBadRequest());
        }
        verify(ordenes, never()).save(any());
    }

    private static OrdenItem item(long id, String descripcion, int cantidad, long costo) {
        OrdenItem item = new OrdenItem();
        item.setId(id);
        item.setDescripcion(descripcion);
        item.setCantidad(cantidad);
        item.setCostoUnitarioClp(costo);
        return item;
    }

    private static String cambios(long anterior1, long nuevo1, long anterior2, long nuevo2) {
        return "{\"items\":[{\"id\":11,\"costoAnteriorClp\":" + anterior1 + ",\"costoUnitarioClp\":" + nuevo1
                + "},{\"id\":12,\"costoAnteriorClp\":" + anterior2 + ",\"costoUnitarioClp\":" + nuevo2 + "}]}";
    }

    private static void autenticar(long opticaId, String rol) {
        UsuarioPrincipal principal = new UsuarioPrincipal(1L, opticaId, "Optica", "Usuario", "a@b.cl", rol, "");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}

