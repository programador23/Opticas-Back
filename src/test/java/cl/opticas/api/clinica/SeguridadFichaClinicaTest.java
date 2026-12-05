package cl.opticas.api.clinica;

import cl.opticas.api.auditoria.InterceptorAuditoria;
import cl.opticas.api.auditoria.ServicioAuditoria;
import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.auth.FiltroJwt;
import cl.opticas.api.auth.ServicioJwt;
import cl.opticas.api.auth.UsuarioPrincipal;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.config.ConfiguracionSeguridad;
import cl.opticas.api.opticas.ServicioOpticas;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La ficha clinica es reservada (Ley 20.584 art. 13). El master es
 * administrador de plataforma, no profesional de la salud, y no tiene base de
 * licitud para tratar datos sensibles de salud (Ley 21.719).
 */
@WebMvcTest(ControladorAtenciones.class)
@Import({ConfiguracionSeguridad.class, FiltroJwt.class, InterceptorAuditoria.class})
class SeguridadFichaClinicaTest {

    @Autowired MockMvc mvc;
    @MockBean ServicioAtenciones atenciones;
    @MockBean ContextoOptica contexto;
    @MockBean ServicioJwt jwt;
    @MockBean ServicioOpticas opticas;
    @MockBean ServicioAuditoria servicioAuditoria;

    @BeforeEach
    void preparar() {
        when(contexto.opticaId()).thenReturn(10L);
        when(contexto.usuarioId()).thenReturn(4L);
        when(contexto.actual()).thenReturn(principal("MASTER"));
    }

    @Test
    @WithMockUser
    void elMasterNoPuedeListarLasAtenciones() throws Exception {
        doThrow(ApiException.prohibido("La ficha clinica solo la consulta el personal que atiende"))
                .when(contexto).exigirClinico();

        mvc.perform(get("/api/atenciones/mias")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void elMasterNoPuedeVerElHistorialDeUnPaciente() throws Exception {
        doThrow(ApiException.prohibido("La ficha clinica solo la consulta el personal que atiende"))
                .when(contexto).exigirClinico();

        mvc.perform(get("/api/atenciones/cliente/8")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void elMasterNoPuedeConsultarElPermisoDeFicha() throws Exception {
        doThrow(ApiException.prohibido("La ficha clinica solo la consulta el personal que atiende"))
                .when(contexto).exigirClinico();

        mvc.perform(get("/api/atenciones/permiso")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void elTecnologoSiPuedeListarSusAtenciones() throws Exception {
        when(contexto.actual()).thenReturn(principal("TECNOLOGO"));
        when(contexto.profesionalId()).thenReturn(3L);
        when(atenciones.historialProfesional(anyLong(), anyLong(), any())).thenReturn(List.of());

        mvc.perform(get("/api/atenciones/mias")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void elAdminVeLasAtencionesDeTodaLaOptica() throws Exception {
        when(contexto.actual()).thenReturn(principal("ADMIN_OPTICA"));
        when(atenciones.historialOptica(anyLong(), any())).thenReturn(List.of());

        mvc.perform(get("/api/atenciones/mias")).andExpect(status().isOk());
    }

    private UsuarioPrincipal principal(String rol) {
        return new UsuarioPrincipal(4L, 10L, "optica pio", "#254EEB", null,
                "Usuario Prueba", "prueba@optica.cl", rol, "hash", 3L);
    }
}
