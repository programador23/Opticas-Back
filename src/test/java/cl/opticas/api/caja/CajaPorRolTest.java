package cl.opticas.api.caja;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.auth.UsuarioPrincipal;
import cl.opticas.api.caja.dto.ResumenCajaDto;
import cl.opticas.api.comun.ManejadorErrores;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El vendedor rinde su turno: la caja se limita al dia en curso aunque pida
 * otro periodo.
 */
class CajaPorRolTest {

    private final ServicioCaja servicioCaja = mock(ServicioCaja.class);
    private final ContextoOptica contexto = mock(ContextoOptica.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ControladorCaja(servicioCaja, contexto))
            .setControllerAdvice(new ManejadorErrores())
            .build();

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar(String rol) {
        UsuarioPrincipal principal = new UsuarioPrincipal(4L, 10L, "Optica Prueba", "#254EEB", null,
                "Usuario Prueba", "prueba@optica.cl", rol, "hash", null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        when(contexto.actual()).thenReturn(principal);
        when(contexto.opticaId()).thenReturn(10L);
        when(servicioCaja.resumen(eq(10L), any(), any(), any())).thenReturn(new ResumenCajaDto(
                LocalDate.now(), LocalDate.now(), 0, 0, 0, 0, 0, List.of(), List.of(), List.of()));
    }

    @Test
    @DisplayName("El vendedor solo consulta la caja del dia en curso")
    void elVendedorSoloVeElDiaEnCurso() throws Exception {
        autenticar("VENDEDOR");

        mvc.perform(get("/api/caja/resumen")
                        .param("desde", "2026-01-01")
                        .param("hasta", "2026-01-31"))
                .andExpect(status().isOk());

        LocalDate hoy = LocalDate.now();
        verify(servicioCaja).resumen(eq(10L), any(), eq(hoy), eq(hoy));
    }

    @Test
    @DisplayName("El administrador conserva el rango solicitado")
    void elAdministradorConservaElRango() throws Exception {
        autenticar("ADMIN_OPTICA");

        mvc.perform(get("/api/caja/resumen")
                        .param("desde", "2026-01-01")
                        .param("hasta", "2026-01-31"))
                .andExpect(status().isOk());

        verify(servicioCaja).resumen(eq(10L), any(), eq(LocalDate.of(2026, 1, 1)), eq(LocalDate.of(2026, 1, 31)));
    }
}

