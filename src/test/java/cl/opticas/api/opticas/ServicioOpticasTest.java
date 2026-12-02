package cl.opticas.api.opticas;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.correlativos.CorrelativoRepositorio;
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
                mock(CorrelativoRepositorio.class), mock(PasswordEncoder.class));
        Optica optica = new Optica();
        optica.setId(42L);
        when(repositorio.findBySlugAndActivaTrue("vision-clara")).thenReturn(Optional.of(optica));
        when(repositorio.findBySlugAndActivaTrue("inactiva")).thenReturn(Optional.empty());
        assertEquals(42L, servicio.idDeSlugActivo("vision-clara"));
        assertThrows(ApiException.class, () -> servicio.idDeSlugActivo("inactiva"));
        verify(repositorio, never()).findById(anyLong());
    }
}
