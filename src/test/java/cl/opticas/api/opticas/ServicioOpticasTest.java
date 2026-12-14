package cl.opticas.api.opticas;

import cl.opticas.api.auth.ServicioGoogle;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.correlativos.CorrelativoRepositorio;
import cl.opticas.api.opticas.dto.SolicitudActualizacionOptica;
import cl.opticas.api.agenda.CitaRepositorio;
import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.clinica.AtencionClinicaRepositorio;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.pagos.PagoSuscripcionRepositorio;
import cl.opticas.api.productos.ProductoRepositorio;
import cl.opticas.api.recetas.RecetaRepositorio;
import cl.opticas.api.sucursales.SucursalRepositorio;
import cl.opticas.api.suscripciones.SuscripcionRepositorio;import cl.opticas.api.sucursales.ServicioSucursales;
import cl.opticas.api.suscripciones.ServicioSuscripciones;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServicioOpticasTest {
    @Test
    void resuelveSoloSlugDeOpticaActiva() {
        OpticaRepositorio repositorio = mock(OpticaRepositorio.class);
        ServicioOpticas servicio = new ServicioOpticas(repositorio, mock(UsuarioRepositorio.class),
                mock(CorrelativoRepositorio.class), mock(ServicioSuscripciones.class), mock(ServicioSucursales.class), mock(SucursalRepositorio.class), mock(RecetaRepositorio.class), mock(AtencionClinicaRepositorio.class), mock(CitaRepositorio.class), mock(OrdenRepositorio.class), mock(cl.opticas.api.ordenes.PagoRepositorio.class), mock(cl.opticas.api.dte.DocumentoTributarioRepositorio.class), mock(cl.opticas.api.dte.FolioCafRepositorio.class), mock(cl.opticas.api.dte.CertificadoEmisorRepositorio.class), mock(cl.opticas.api.dte.DatosTributariosRepositorio.class), mock(PagoSuscripcionRepositorio.class), mock(cl.opticas.api.suscripciones.PlanHistorialRepositorio.class), mock(SuscripcionRepositorio.class), mock(ProfesionalRepositorio.class), mock(ClienteRepositorio.class), mock(ProductoRepositorio.class), mock(PasswordEncoder.class), mock(ServicioGoogle.class));
        Optica optica = new Optica();
        optica.setId(42L);
        when(repositorio.findBySlugAndActivaTrue("vision-clara")).thenReturn(Optional.of(optica));
        when(repositorio.findBySlugAndActivaTrue("inactiva")).thenReturn(Optional.empty());
        assertEquals(42L, servicio.idDeSlugActivo("vision-clara"));
        assertThrows(ApiException.class, () -> servicio.idDeSlugActivo("inactiva"));
        verify(repositorio, never()).findById(anyLong());
    }

    @Test
    void normalizaElColorDeMarcaAlActualizar() {
        OpticaRepositorio repositorio = mock(OpticaRepositorio.class);
        ServicioOpticas servicio = new ServicioOpticas(repositorio, mock(UsuarioRepositorio.class),
                mock(CorrelativoRepositorio.class), mock(ServicioSuscripciones.class), mock(ServicioSucursales.class), mock(SucursalRepositorio.class), mock(RecetaRepositorio.class), mock(AtencionClinicaRepositorio.class), mock(CitaRepositorio.class), mock(OrdenRepositorio.class), mock(cl.opticas.api.ordenes.PagoRepositorio.class), mock(cl.opticas.api.dte.DocumentoTributarioRepositorio.class), mock(cl.opticas.api.dte.FolioCafRepositorio.class), mock(cl.opticas.api.dte.CertificadoEmisorRepositorio.class), mock(cl.opticas.api.dte.DatosTributariosRepositorio.class), mock(PagoSuscripcionRepositorio.class), mock(cl.opticas.api.suscripciones.PlanHistorialRepositorio.class), mock(SuscripcionRepositorio.class), mock(ProfesionalRepositorio.class), mock(ClienteRepositorio.class), mock(ProductoRepositorio.class), mock(PasswordEncoder.class), mock(ServicioGoogle.class));
        Optica optica = new Optica();
        optica.setId(7L);
        optica.setRutEmpresa("761234560");
        when(repositorio.findById(7L)).thenReturn(Optional.of(optica));
        when(repositorio.save(any(Optica.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio.actualizar(7L, new SolicitudActualizacionOptica("Optica", "76.123.456-0",
                "Calle 1", "Nunoa", null, "#16a34a", true));

        assertEquals("#16A34A", optica.getColorMarca());
    }

    @Test
    void usaElColorPorDefectoCuandoNoSeIndica() {
        OpticaRepositorio repositorio = mock(OpticaRepositorio.class);
        ServicioOpticas servicio = new ServicioOpticas(repositorio, mock(UsuarioRepositorio.class),
                mock(CorrelativoRepositorio.class), mock(ServicioSuscripciones.class), mock(ServicioSucursales.class), mock(SucursalRepositorio.class), mock(RecetaRepositorio.class), mock(AtencionClinicaRepositorio.class), mock(CitaRepositorio.class), mock(OrdenRepositorio.class), mock(cl.opticas.api.ordenes.PagoRepositorio.class), mock(cl.opticas.api.dte.DocumentoTributarioRepositorio.class), mock(cl.opticas.api.dte.FolioCafRepositorio.class), mock(cl.opticas.api.dte.CertificadoEmisorRepositorio.class), mock(cl.opticas.api.dte.DatosTributariosRepositorio.class), mock(PagoSuscripcionRepositorio.class), mock(cl.opticas.api.suscripciones.PlanHistorialRepositorio.class), mock(SuscripcionRepositorio.class), mock(ProfesionalRepositorio.class), mock(ClienteRepositorio.class), mock(ProductoRepositorio.class), mock(PasswordEncoder.class), mock(ServicioGoogle.class));
        Optica optica = new Optica();
        optica.setId(7L);
        optica.setRutEmpresa("761234560");
        when(repositorio.findById(7L)).thenReturn(Optional.of(optica));
        when(repositorio.save(any(Optica.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio.actualizar(7L, new SolicitudActualizacionOptica("Optica", "76.123.456-0",
                "Calle 1", "Nunoa", null, null, true));

        assertEquals("#254EEB", optica.getColorMarca());
    }
}
