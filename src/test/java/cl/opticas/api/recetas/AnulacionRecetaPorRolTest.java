package cl.opticas.api.recetas;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.auth.UsuarioPrincipal;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.ManejadorErrores;
import cl.opticas.api.recetas.exportacion.ExportadorLibroRecetas;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El vendedor consulta el libro de recetas, pero anular es un acto reservado
 * al profesional que la emitio o al administrador.
 */
class AnulacionRecetaPorRolTest {

    private final ServicioRecetas servicioRecetas = mock(ServicioRecetas.class);
    private final ContextoOptica contexto = mock(ContextoOptica.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ControladorLibroRecetas(servicioRecetas,
                    mock(ExportadorLibroRecetas.class), contexto))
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
        when(contexto.usuarioId()).thenReturn(4L);
    }

    @Test
    @DisplayName("El vendedor no puede anular una receta")
    void elVendedorNoAnula() throws Exception {
        autenticar("VENDEDOR");
        doThrow(ApiException.prohibido("Esta operacion requiere rol ADMIN_OPTICA o TECNOLOGO"))
                .when(contexto).exigirOperador();

        mvc.perform(patch("/api/libro-recetas/42/anular")
                        .contentType("application/json")
                        .content("{\"motivo\":\"Error de digitacion\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(servicioRecetas);
    }

    @Test
    @DisplayName("El administrador si puede anular una receta")
    void elAdministradorAnula() throws Exception {
        autenticar("ADMIN_OPTICA");
        when(servicioRecetas.anular(anyLong(), anyLong(), anyLong(), any())).thenReturn(null);

        mvc.perform(patch("/api/libro-recetas/42/anular")
                        .contentType("application/json")
                        .content("{\"motivo\":\"Error de digitacion\"}"))
                .andExpect(status().isOk());
    }
}
