package cl.opticas.api.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class ControladorAutenticacion {

    private final ServicioAutenticacion servicioAutenticacion;
    private final ContextoOptica contextoOptica;

    public ControladorAutenticacion(ServicioAutenticacion servicioAutenticacion,
                                    ContextoOptica contextoOptica) {
        this.servicioAutenticacion = servicioAutenticacion;
        this.contextoOptica = contextoOptica;
    }

    @PostMapping("/login")
    public ServicioAutenticacion.RespuestaLogin login(@Valid @RequestBody SolicitudLogin solicitud) {
        return servicioAutenticacion.login(
                new ServicioAutenticacion.SolicitudLogin(solicitud.email(), solicitud.password()));
    }

    @GetMapping("/sesion")
    public ServicioAutenticacion.DatosSesion sesion() {
        UsuarioPrincipal principal = contextoOptica.actual();
        return new ServicioAutenticacion.DatosSesion(
                principal.getId(),
                principal.getNombre(),
                principal.getEmail(),
                principal.getRol(),
                principal.getOpticaId(),
                principal.getOpticaNombre(),
                principal.getOpticaColor(),
                principal.getOpticaLogoHash(),
                principal.getProfesionalId()
        );
    }

    /** El master cambia la optica activa y recibe un token nuevo. */
    @PostMapping("/optica")
    public ServicioAutenticacion.RespuestaLogin cambiarOptica(
            @Valid @RequestBody SolicitudCambioOptica solicitud) {
        return servicioAutenticacion.cambiarOptica(contextoOptica.actual(), solicitud.opticaId());
    }

    public record SolicitudCambioOptica(
            @NotNull(message = "Debe indicar la optica")
            Long opticaId
    ) {
    }

    public record SolicitudLogin(
            @NotBlank(message = "El correo es obligatorio")
            @Email(message = "El correo no tiene un formato valido")
            String email,
            @NotBlank(message = "La contrasena es obligatoria")
            String password
    ) {
    }
}
