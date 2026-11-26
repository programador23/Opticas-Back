package cl.opticas.api.auth;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.usuarios.Usuario;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServicioAutenticacion {

    private final UsuarioRepositorio usuarioRepositorio;
    private final PasswordEncoder passwordEncoder;
    private final ServicioJwt servicioJwt;

    public ServicioAutenticacion(UsuarioRepositorio usuarioRepositorio,
                                 PasswordEncoder passwordEncoder,
                                 ServicioJwt servicioJwt) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.passwordEncoder = passwordEncoder;
        this.servicioJwt = servicioJwt;
    }

    @Transactional(readOnly = true)
    public RespuestaLogin login(SolicitudLogin solicitud) {
        Usuario usuario = usuarioRepositorio.findByEmailIgnoreCase(solicitud.email().trim())
                .orElseThrow(() -> ApiException.solicitudInvalida("Correo o contrasena incorrectos"));

        if (!usuario.isActivo() || !usuario.getOptica().isActiva()) {
            throw ApiException.prohibido("La cuenta o la optica se encuentra deshabilitada");
        }
        if (!passwordEncoder.matches(solicitud.password(), usuario.getPasswordHash())) {
            throw ApiException.solicitudInvalida("Correo o contrasena incorrectos");
        }

        UsuarioPrincipal principal = UsuarioPrincipal.desde(usuario);
        String token = servicioJwt.generar(principal);

        return new RespuestaLogin(
                token,
                "Bearer",
                servicioJwt.getMinutosExpiracion() * 60,
                new DatosSesion(
                        principal.getId(),
                        principal.getNombre(),
                        principal.getEmail(),
                        principal.getRol(),
                        principal.getOpticaId(),
                        principal.getOpticaNombre()
                )
        );
    }

    public record SolicitudLogin(String email, String password) {
    }

    public record DatosSesion(Long usuarioId, String nombre, String email, String rol,
                              Long opticaId, String opticaNombre) {
    }

    public record RespuestaLogin(String token, String tipo, long expiraEnSegundos, DatosSesion sesion) {
    }
}
