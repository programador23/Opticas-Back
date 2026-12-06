package cl.opticas.api.agenda;

import cl.opticas.api.auditoria.InterceptorAuditoria;
import cl.opticas.api.auditoria.ServicioAuditoria;
import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.auth.FiltroJwt;
import cl.opticas.api.auth.ServicioJwt;
import cl.opticas.api.config.ConfiguracionSeguridad;
import cl.opticas.api.opticas.ServicioOpticas;
import cl.opticas.api.comun.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

import java.util.List;
import java.time.LocalDateTime;
import java.time.LocalDate;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({ControladorReservaPublica.class, ControladorProfesionales.class, ControladorAgenda.class})
@Import({ConfiguracionSeguridad.class, FiltroJwt.class, InterceptorAuditoria.class})
class SeguridadReservaTest {
    @Autowired MockMvc mvc;
    @MockBean ServicioProfesionales profesionales;
    @MockBean ServicioAgenda agenda;
    @MockBean ContextoOptica contexto;
    @MockBean ServicioJwt jwt;
    @MockBean ServicioOpticas opticas;
    @MockBean cl.opticas.api.sucursales.ServicioSucursales sucursales;
    @MockBean ServicioAuditoria servicioAuditoria;

    @BeforeEach
    void opticaActiva() {
        when(opticas.idDeSlugActivo("vision-clara")).thenReturn(10L);
    }

    @Test
    void soloRutasPublicasExplicitasNoRequierenSesion() throws Exception {
        when(profesionales.info(10L)).thenReturn(new ServicioProfesionales.ReservaInfo(10L, "Optica", "#254EEB", null,
                List.of(new ServicioProfesionales.ProfesionalPublico(1L, "Ana", 30))));
        mvc.perform(get("/api/publico/opticas/vision-clara/reserva"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Optica"))
                .andExpect(jsonPath("$.profesionales[0].nombre").value("Ana"))
                .andExpect(jsonPath("$.profesionales[0].horarios").doesNotExist());
        mvc.perform(get("/api/agenda/profesionales")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/agenda/enlace")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/publico/opticas/vision-clara/reserva")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/publico/opticas/vision-clara/otro")).andExpect(status().isUnauthorized());
    }

    @Test
    void reservaPublicaValidaEntradaAntesDeInvocarServicio() throws Exception {
        mvc.perform(post("/api/publico/opticas/vision-clara/reservas")
                        .contentType("application/json")
                        .content("{\"profesionalId\":1,\"fecha\":\"2099-01-01\",\"hora\":\"99:99\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(agenda);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ",\"pacienteRut\":null", ",\"pacienteRut\":\"\"", ",\"pacienteRut\":\"   \""})
    void reservaAceptaRutOmitidoONuloOVacio(String campoRut) throws Exception {
        var matriz = new cl.opticas.api.sucursales.Sucursal();
        matriz.setId(1L);
        when(sucursales.matriz(anyLong())).thenReturn(matriz);
        when(agenda.reservar(eq(10L), any(), any())).thenReturn(new ServicioAgenda.ReservaCreada(
                LocalDateTime.of(2099, 1, 1, 9, 0), LocalDateTime.of(2099, 1, 1, 9, 30), "Ana"));
        mvc.perform(post("/api/publico/opticas/vision-clara/reservas").contentType("application/json")
                .content("{\"profesionalId\":1,\"fecha\":\"2099-01-01\",\"hora\":\"09:00\","
                        + "\"pacienteNombre\":\"Paciente\",\"pacienteTelefono\":\"123\"" + campoRut + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profesionalNombre").value("Ana"));
        verify(agenda).reservar(eq(10L), any(), any());
    }

    @Test
    void reservaMantieneLimiteDeRut() throws Exception {
        mvc.perform(post("/api/publico/opticas/vision-clara/reservas").contentType("application/json")
                .content("{\"profesionalId\":1,\"fecha\":\"2099-01-01\",\"hora\":\"09:00\","
                        + "\"pacienteNombre\":\"Paciente\",\"pacienteTelefono\":\"123\","
                        + "\"pacienteRut\":\"123456789012345678901\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(agenda);
    }

    @Test
    @WithMockUser
    void enlaceUsaOpticaDeSesion() throws Exception {
        when(contexto.opticaId()).thenReturn(10L);
        when(opticas.enlace(10L)).thenReturn(new ServicioOpticas.EnlaceAgenda("vision-clara"));
        mvc.perform(get("/api/agenda/enlace"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.slug").value("vision-clara"));
        verify(opticas).enlace(10L);
    }

    @Test
    void slugDesconocidoOInactivoNoAccedeAgenda() throws Exception {
        when(opticas.idDeSlugActivo("inactiva")).thenThrow(ApiException.noEncontrado("Optica no encontrada"));
        mvc.perform(get("/api/publico/opticas/inactiva/reserva")).andExpect(status().isNotFound());
        verifyNoInteractions(profesionales, agenda);
    }

    @Test
    void disponibilidadResuelveSlugYConservaOptica() throws Exception {
        when(profesionales.disponibilidad(10L, 7L, LocalDate.of(2099, 1, 1), true))
                .thenReturn(List.of("09:00"));
        mvc.perform(get("/api/publico/opticas/vision-clara/disponibilidad")
                        .param("profesionalId", "7").param("fecha", "2099-01-01"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0]").value("09:00"));
        verify(profesionales).disponibilidad(10L, 7L, LocalDate.of(2099, 1, 1), true);
    }
}
