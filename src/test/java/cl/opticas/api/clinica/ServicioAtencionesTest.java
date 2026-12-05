package cl.opticas.api.clinica;

import cl.opticas.api.agenda.Profesional;
import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.clinica.dto.AtencionDto;
import cl.opticas.api.clinica.dto.SolicitudAtencion;
import cl.opticas.api.auditoria.ServicioAuditoria;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioAtencionesTest {

    private static final Long OPTICA = 10L;
    private static final Long PROFESIONAL = 3L;
    private static final Long USUARIO = 14L;
    private static final Long CLIENTE = 8L;

    @Mock AtencionClinicaRepositorio atenciones;
    @Mock ClienteRepositorio clientes;
    @Mock ProfesionalRepositorio profesionales;
    @Mock UsuarioRepositorio usuarios;
    @Mock ServicioAuditoria auditoria;
    @Spy FirmaFicha firmaFicha = new FirmaFicha();
    @InjectMocks ServicioAtenciones servicio;

    private Cliente cliente;
    private Profesional profesional;

    @BeforeEach
    void preparar() {
        cliente = new Cliente();
        cliente.setId(CLIENTE);
        cliente.setOpticaId(OPTICA);
        cliente.setNombreCompleto("Paciente Prueba");
        cliente.setRut("12345678-5");

        profesional = new Profesional();
        profesional.setId(PROFESIONAL);
        profesional.setOpticaId(OPTICA);
        profesional.setNombre("Ana Tecnologa");
    }

    @Test
    void registraLaAtencionConElProfesionalDelToken() {
        when(clientes.findByIdAndOpticaId(CLIENTE, OPTICA)).thenReturn(Optional.of(cliente));
        when(profesionales.findByIdAndOpticaId(PROFESIONAL, OPTICA)).thenReturn(Optional.of(profesional));
        when(atenciones.save(any(AtencionClinica.class))).thenAnswer(inv -> inv.getArgument(0));

        AtencionDto dto = servicio.registrar(OPTICA, PROFESIONAL, USUARIO, true, false, solicitud(false, null));

        assertThat(dto.clienteNombre()).isEqualTo("Paciente Prueba");
        assertThat(dto.profesionalNombre()).isEqualTo("Ana Tecnologa");
        assertThat(dto.diagnosticoCie10()).isEqualTo("H52.1");
        assertThat(dto.derivado()).isFalse();
    }

    @Test
    void rechazaLaDerivacionSinMotivo() {
        when(clientes.findByIdAndOpticaId(CLIENTE, OPTICA)).thenReturn(Optional.of(cliente));
        when(profesionales.findByIdAndOpticaId(PROFESIONAL, OPTICA)).thenReturn(Optional.of(profesional));

        assertThatThrownBy(() -> servicio.registrar(OPTICA, PROFESIONAL, USUARIO, true, false, solicitud(true, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("motivo de la derivacion");
    }

    @Test
    void aceptaLaDerivacionConMotivo() {
        when(clientes.findByIdAndOpticaId(CLIENTE, OPTICA)).thenReturn(Optional.of(cliente));
        when(profesionales.findByIdAndOpticaId(PROFESIONAL, OPTICA)).thenReturn(Optional.of(profesional));
        when(atenciones.save(any(AtencionClinica.class))).thenAnswer(inv -> inv.getArgument(0));

        AtencionDto dto = servicio.registrar(OPTICA, PROFESIONAL, USUARIO, true, false,
                solicitud(true, "Sospecha de catarata, requiere evaluacion oftalmologica"));

        assertThat(dto.derivado()).isTrue();
        assertThat(dto.motivoDerivacion()).contains("catarata");
    }

    @Test
    void rechazaUnClienteDeOtraOptica() {
        when(clientes.findByIdAndOpticaId(CLIENTE, OPTICA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.registrar(OPTICA, PROFESIONAL, USUARIO, true, false, solicitud(false, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Cliente no encontrado");
    }

    @Test
    void rechazaUnaCitaQueYaTieneAtencion() {
        when(clientes.findByIdAndOpticaId(CLIENTE, OPTICA)).thenReturn(Optional.of(cliente));
        when(profesionales.findByIdAndOpticaId(PROFESIONAL, OPTICA)).thenReturn(Optional.of(profesional));
        when(atenciones.existsByCitaId(99L)).thenReturn(true);

        SolicitudAtencion conCita = new SolicitudAtencion(CLIENTE, null, 99L, null, null, null,
                false, false, false,
                null, null, null, null, null, null, null, null,
                null, null, null, null, null, null,
                null, null, null, null, null,
                false, null);
        assertThatThrownBy(() -> servicio.registrar(OPTICA, PROFESIONAL, USUARIO, true, false, conCita))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("ya tiene una atencion");
    }

    @Test
    void elTecnologoSiemprePuedeCrearFicha() {
        assertThat(servicio.puedeCrearFicha(OPTICA, true, false)).isTrue();
    }

    @Test
    void elAdminNoPuedeCrearFichaSiLaOpticaTieneTecnologo() {
        when(usuarios.countByOpticaIdAndRolAndActivoTrue(OPTICA, "TECNOLOGO")).thenReturn(1L);

        assertThat(servicio.puedeCrearFicha(OPTICA, false, false)).isFalse();
    }

    @Test
    void elAdminPuedeCrearFichaSiLaOpticaNoTieneTecnologo() {
        when(usuarios.countByOpticaIdAndRolAndActivoTrue(OPTICA, "TECNOLOGO")).thenReturn(0L);

        assertThat(servicio.puedeCrearFicha(OPTICA, false, false)).isTrue();
    }

    @Test
    void rechazaAlAdminQueIntentaCrearFichaConTecnologoEnLaOptica() {
        when(clientes.findByIdAndOpticaId(CLIENTE, OPTICA)).thenReturn(Optional.of(cliente));
        when(profesionales.findByIdAndOpticaId(PROFESIONAL, OPTICA)).thenReturn(Optional.of(profesional));
        when(usuarios.countByOpticaIdAndRolAndActivoTrue(OPTICA, "TECNOLOGO")).thenReturn(1L);

        assertThatThrownBy(() -> servicio.registrar(OPTICA, PROFESIONAL, USUARIO, false, false,
                solicitud(false, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("tecnologo de la optica");
    }

    /**
     * Optica atendida por una sola persona: el admin tiene profesional propio y
     * firma sus propias fichas aunque exista un tecnologo en la optica.
     */
    @Test
    void elAdminConProfesionalPropioPuedeCrearFicha() {
        assertThat(servicio.puedeCrearFicha(OPTICA, false, true)).isTrue();
    }

    private SolicitudAtencion solicitud(boolean derivado, String motivoDerivacion) {        return new SolicitudAtencion(
                CLIENTE, null, null, null,
                "Control anual", "Usa lentes desde los 20 anos",
                true, false, false,
                new BigDecimal("0.4"), new BigDecimal("0.5"),
                new BigDecimal("1.0"), new BigDecimal("1.0"),
                new BigDecimal("0.8"), new BigDecimal("0.8"),
                new BigDecimal("1.0"), new BigDecimal("1.0"),
                new BigDecimal("-2.25"), new BigDecimal("-0.50"), 175,
                new BigDecimal("-2.00"), new BigDecimal("-0.75"), 10,
                new BigDecimal("14.5"), new BigDecimal("15.0"),
                "H52.1", "Miopia con astigmatismo",
                "Se prescribe lentes monofocales",
                derivado, motivoDerivacion);
    }
}
