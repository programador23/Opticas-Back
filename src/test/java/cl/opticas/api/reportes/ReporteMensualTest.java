package cl.opticas.api.reportes;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.auth.UsuarioPrincipal;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ManejadorErrores;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.reportes.exportacion.ExportadorReporteMargenes;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReporteMensualTest {
    private final OrdenRepositorio ordenes = mock(OrdenRepositorio.class);
    private final OpticaRepositorio opticas = mock(OpticaRepositorio.class);
    private final cl.opticas.api.sucursales.SucursalRepositorio sucursales =
            mock(cl.opticas.api.sucursales.SucursalRepositorio.class);
    private final ServicioReportes servicio = new ServicioReportes(ordenes, mock(ClienteRepositorio.class));
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControladorReportes(
            servicio, new ExportadorReporteMargenes(), opticas, new ContextoOptica(mock(cl.opticas.api.agenda.ProfesionalRepositorio.class), mock(cl.opticas.api.usuarios.UsuarioRepositorio.class), sucursales)))
            .setControllerAdvice(new ManejadorErrores()).build();

    @BeforeEach
    void preparar() {
        cl.opticas.api.sucursales.Sucursal matriz = new cl.opticas.api.sucursales.Sucursal();
        matriz.setId(2L);
        when(sucursales.findByOpticaIdAndEsMatrizTrue(anyLong())).thenReturn(Optional.of(matriz));
        autenticar(10L, "ADMIN_OPTICA");
    }

    @AfterEach
    void limpiarSeguridad() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void agrupaDoceMesesIncluyeCerosYPermiteUtilidadNegativa() {
        when(ordenes.ventasDelRango(eq(10L), any(), any(), any())).thenReturn(List.of(
                orden(LocalDate.of(2024, 1, 1), 10000, 3000),
                orden(LocalDate.of(2024, 1, 31), 2000, 1000),
                orden(LocalDate.of(2024, 2, 29), 1000, 2500)));
        var reporte = servicio.mensual(10L, 2L, 2024);
        assertEquals(12, reporte.meses().size());
        assertEquals("2024-01", reporte.meses().get(0).mes());
        assertEquals(12000, reporte.meses().get(0).ventasClp());
        assertEquals(4000, reporte.meses().get(0).costosClp());
        assertEquals(8000, reporte.meses().get(0).utilidadClp());
        assertEquals(LocalDate.of(2024, 2, 29), reporte.meses().get(1).hasta());
        assertEquals(-1500, reporte.meses().get(1).utilidadClp());
        assertEquals(0, reporte.meses().get(2).ventasClp());
        assertEquals("2024-12", reporte.mesComparacion());
        verify(ordenes).ventasDelRango(eq(10L), any(), eq(LocalDate.of(2024, 1, 1).atStartOfDay()),
                eq(LocalDate.of(2025, 1, 1).atStartOfDay()));
    }

    @Test
    void periodoPredeterminadoCruzaAniosYComparaMesAnterior() {
        YearMonth actual = YearMonth.now();
        YearMonth anterior = actual.minusMonths(1);
        when(ordenes.ventasDelRango(eq(10L), any(), any(), any())).thenReturn(List.of(
                orden(anterior.atDay(1), 5000, 1000), orden(actual.atDay(1), 7500, 2000)));
        var reporte = servicio.mensual(10L, 2L, null);
        assertEquals(12, reporte.meses().size());
        assertEquals(actual.minusMonths(11).toString(), reporte.meses().get(0).mes());
        assertEquals(actual.toString(), reporte.mesComparacion());
        assertEquals(anterior.toString(), reporte.mesAnterior());
        assertEquals(5000, reporte.ventasMesAnteriorClp());
        assertEquals(7500, reporte.meses().get(11).ventasClp());
    }

    @Test
    void eneroSeComparaConDiciembreAunqueElFiltroSeaAnual() {
        when(ordenes.ventasDelRango(eq(10L), any(), any(), any())).thenReturn(List.of(
                orden(LocalDate.of(2023, 12, 31), 5000, 1000),
                orden(LocalDate.of(2024, 1, 1), 7500, 2000)));
        var reporte = servicio.mensual(10L, 2L, 2024, YearMonth.of(2024, 1));
        assertEquals("2024-01", reporte.mesComparacion());
        assertEquals("2023-12", reporte.mesAnterior());
        assertEquals(5000, reporte.ventasMesAnteriorClp());
        assertEquals(7500, reporte.meses().get(0).ventasClp());
        assertEquals(12, reporte.meses().size());
        verify(ordenes).ventasDelRango(eq(10L), any(), eq(LocalDate.of(2023, 12, 1).atStartOfDay()),
                eq(LocalDate.of(2025, 1, 1).atStartOfDay()));
    }

    @Test
    void exportacionUsaLosMismosDatosMensuales() throws Exception {
        when(ordenes.ventasDelRango(eq(10L), any(), any(), any()))
                .thenReturn(List.of(orden(LocalDate.of(2024, 2, 29), 1000, 2500)));
        Optica optica = new Optica();
        optica.setNombre("Optica");
        when(opticas.findById(10L)).thenReturn(Optional.of(optica));
        byte[] bytes = mvc.perform(get("/api/reportes/mensual/exportar").param("anio", "2024"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("ventas-mensuales-2024-01_2024-12.xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        try (var libro = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var febrero = libro.getSheetAt(0).getRow(4);
            assertEquals("2024-02", febrero.getCell(0).getStringCellValue());
            assertEquals(1000, febrero.getCell(1).getNumericCellValue());
            assertEquals(2500, febrero.getCell(2).getNumericCellValue());
            assertEquals(-1500, febrero.getCell(3).getNumericCellValue());
        }
    }

    @Test
    void exigeAdministradorYAislaLaOptica() throws Exception {
        autenticar(10L, "VENDEDOR");
        mvc.perform(get("/api/reportes/mensual")).andExpect(status().isForbidden());
        mvc.perform(get("/api/reportes/mensual/exportar")).andExpect(status().isForbidden());
        verifyNoInteractions(ordenes);
        autenticar(20L, "ADMIN_OPTICA");
        mvc.perform(get("/api/reportes/mensual").param("opticaId", "10"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.meses.length()").value(12));
        verify(ordenes).ventasDelRango(eq(20L), any(), any(), any());
    }

    @Test
    void rechazaAniosInvalidosYFuturos() throws Exception {
        mvc.perform(get("/api/reportes/mensual").param("anio", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/reportes/mensual").param("anio", String.valueOf(YearMonth.now().getYear() + 1)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(ordenes);
    }

    private static Orden orden(LocalDate fecha, long ventas, long costos) {
        Orden orden = new Orden();
        orden.setCreadoEn(fecha.atStartOfDay());
        orden.setTotalClp(ventas);
        orden.setCostoTotalClp(costos);
        return orden;
    }

    private static void autenticar(long opticaId, String rol) {
        UsuarioPrincipal principal = new UsuarioPrincipal(1L, opticaId, "Optica", "Usuario", "a@b.cl", rol, "");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}


