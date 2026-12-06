package cl.opticas.api.auth;

import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.sucursales.SucursalRepositorio;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * El vendedor atiende mostrador: consulta la agenda y el libro de recetas,
 * pero no ejecuta actos reservados al profesional.
 */
class AccesoVendedorTest {

    private final ContextoOptica contexto = new ContextoOptica(
            mock(ProfesionalRepositorio.class),
            mock(UsuarioRepositorio.class),
            mock(SucursalRepositorio.class));

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar(String rol) {
        UsuarioPrincipal principal = new UsuarioPrincipal(4L, 10L, "Optica Prueba", "#254EEB", null,
                "Usuario Prueba", "prueba@optica.cl", rol, "hash", null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @Test
    @DisplayName("El vendedor entra al mostrador")
    void elVendedorEntraAlMostrador() {
        autenticar("VENDEDOR");
        assertThatCode(contexto::exigirMostrador).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("El vendedor no ejecuta actos reservados al operador")
    void elVendedorNoEsOperador() {
        autenticar("VENDEDOR");
        assertThatThrownBy(contexto::exigirOperador)
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("ADMIN_OPTICA o TECNOLOGO");
    }

    @Test
    @DisplayName("El vendedor no administra la optica")
    void elVendedorNoEsAdmin() {
        autenticar("VENDEDOR");
        assertThatThrownBy(contexto::exigirAdmin).isInstanceOf(ApiException.class);
    }

    @Test
    @DisplayName("El tecnologo conserva el acceso de mostrador")
    void elTecnologoSigueEntrandoAlMostrador() {
        autenticar("TECNOLOGO");
        assertThatCode(contexto::exigirMostrador).doesNotThrowAnyException();
    }
}
