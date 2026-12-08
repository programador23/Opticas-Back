package cl.opticas.api.auth;

import cl.opticas.api.auditoria.ServicioAuditoria;
import cl.opticas.api.comun.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class ControladorAutenticacion {

    private final ServicioAutenticacion servicioAutenticacion;
    private final ContextoOptica contextoOptica;
    private final ServicioAuditoria servicioAuditoria;
    private final LimitadorIntentosLogin limitador;

    public ControladorAutenticacion(ServicioAutenticacion servicioAutenticacion,
                                    ContextoOptica contextoOptica,
                                    ServicioAuditoria servicioAuditoria,
                                    LimitadorIntentosLogin limitador) {
        this.servicioAutenticacion = servicioAutenticacion;
        this.contextoOptica = contextoOptica;
        this.servicioAuditoria = servicioAuditoria;
        this.limitador = limitador;
    }

    @PostMapping("/login")
    public ServicioAutenticacion.RespuestaLogin login(@Valid @RequestBody SolicitudLogin solicitud,
                                                      HttpServletRequest peticion) {
        String ip = ipCliente(peticion);
        limitador.exigirNoBloqueado(solicitud.email(), ip);
        try {
            ServicioAutenticacion.RespuestaLogin respuesta = servicioAutenticacion.login(
                    new ServicioAutenticacion.SolicitudLogin(solicitud.email(), solicitud.password()));
            limitador.registrarExito(solicitud.email());
            servicioAuditoria.registrarLogin(solicitud.email(), true, respuesta.sesion(), peticion);
            return respuesta;
        } catch (ApiException ex) {
            // Solo los fallos de credenciales cuentan: una optica deshabilitada
            // o una suscripcion vencida no deben bloquear la cuenta.
            if (ex.getEstado().value() == 400) {
                limitador.registrarFallo(solicitud.email(), ip);
            }
            servicioAuditoria.registrarLogin(solicitud.email(), false, peticion);
            throw ex;
        }
    }

    /**
     * Login con Google. El frontend envia el ID token que entrega Google
     * Sign-In; el backend lo verifica y emite el mismo JWT que el login normal.
     */
    @PostMapping("/google")
    public ServicioAutenticacion.RespuestaLogin loginConGoogle(
            @Valid @RequestBody SolicitudGoogle solicitud,
            HttpServletRequest peticion) {
        ServicioAutenticacion.RespuestaLogin respuesta =
                servicioAutenticacion.loginConGoogle(solicitud.idToken());
        servicioAuditoria.registrarLogin(respuesta.sesion().email(), true, respuesta.sesion(), peticion);
        return respuesta;
    }

    /**
     * IP del cliente. Detras de un proxy (Cloud Run, Firebase Hosting) la IP
     * real viene en X-Forwarded-For; se toma la primera de la lista.
     */
    private static String ipCliente(HttpServletRequest peticion) {
        String reenviada = peticion.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            return reenviada.split(",")[0].trim();
        }
        return peticion.getRemoteAddr();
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
                // Se resuelve en cada consulta: si el administrador vincula o
                // desvincula al usuario, la sesion lo refleja sin reingresar.
                contextoOptica.profesionalIdOpcional(),
                contextoOptica.sucursalId()
        );
    }

    /** El master cambia la optica activa y recibe un token nuevo. */
    @PostMapping("/optica")
    public ServicioAutenticacion.RespuestaLogin cambiarOptica(
            @Valid @RequestBody SolicitudCambioOptica solicitud) {
        return servicioAutenticacion.cambiarOptica(contextoOptica.actual(), solicitud.opticaId());
    }

    /**
     * El admin y el master cambian la sucursal activa y reciben un token nuevo.
     * El resto de los roles opera siempre en la sucursal que les asignaron.
     */
    @PostMapping("/sucursal")
    public ServicioAutenticacion.RespuestaLogin cambiarSucursal(
            @Valid @RequestBody SolicitudCambioSucursal solicitud) {
        return servicioAutenticacion.cambiarSucursal(
                contextoOptica.actual(), solicitud.sucursalId());
    }

    /**
     * Cambio de contrasena del propio usuario. Sirve para cualquier rol,
     * incluido el master, que no tiene optica y no puede usar el endpoint de
     * administracion de usuarios.
     */
    @PutMapping("/password")
    public ResponseEntity<Void> cambiarPassword(@Valid @RequestBody SolicitudCambioPassword solicitud) {
        servicioAutenticacion.cambiarPasswordPropia(contextoOptica.actual(),
                solicitud.passwordActual(), solicitud.passwordNueva());
        return ResponseEntity.noContent().build();
    }

    public record SolicitudCambioPassword(
            @NotBlank(message = "La contrasena actual es obligatoria")
            String passwordActual,
            @NotBlank(message = "La contrasena nueva es obligatoria")
            @Size(min = 8, max = 72, message = "La contrasena debe tener al menos 8 caracteres")
            String passwordNueva
    ) {
    }

    public record SolicitudCambioOptica(
            @NotNull(message = "Debe indicar la optica")
            Long opticaId
    ) {
    }

    public record SolicitudCambioSucursal(
            @NotNull(message = "Debe indicar la sucursal")
            Long sucursalId
    ) {
    }

    public record SolicitudGoogle(
            @NotBlank(message = "Falta el token de Google")
            String idToken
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