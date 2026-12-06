package cl.opticas.api.suscripciones;

import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.opticas.ServicioLogos;
import cl.opticas.api.opticas.ServicioOpticas;
import cl.opticas.api.opticas.dto.OpticaDto;
import cl.opticas.api.opticas.dto.SolicitudOptica;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Registro publico de opticas. Crea la optica con su administrador y arranca
 * el periodo de prueba. No requiere sesion.
 */
@RestController
@RequestMapping("/api/publico")
public class ControladorRegistro {

    private final ServicioOpticas servicioOpticas;
    private final OpticaRepositorio opticaRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final ServicioLogos servicioLogos;

    public ControladorRegistro(ServicioOpticas servicioOpticas,
                               OpticaRepositorio opticaRepositorio,
                               UsuarioRepositorio usuarioRepositorio,
                               ServicioLogos servicioLogos) {
        this.servicioOpticas = servicioOpticas;
        this.opticaRepositorio = opticaRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.servicioLogos = servicioLogos;
    }

    @PostMapping("/registro")
    public RegistroCreado registrar(@Valid @RequestBody SolicitudRegistro solicitud) {
        // Se reutiliza el alta de opticas: valida RUT, correo unico, crea el
        // administrador, los correlativos y la prueba gratuita.
        OpticaDto optica = servicioOpticas.crear(new SolicitudOptica(
                solicitud.nombreOptica(),
                solicitud.rutEmpresa(),
                solicitud.direccion(),
                solicitud.comuna(),
                solicitud.telefono(),
                solicitud.colorMarca(),
                solicitud.adminNombre(),
                solicitud.adminEmail(),
                solicitud.adminPassword(),
                solicitud.googleIdToken()
        ));
        Optica entidad = opticaRepositorio.findById(optica.id()).orElseThrow();
        return new RegistroCreado(optica.id(), optica.nombre(), entidad.getSlug(),
                ServicioSuscripciones.DIAS_PRUEBA);
    }

    /**
     * Registro con logo en la misma peticion. El logo es opcional: si no se
     * adjunta, la optica queda con el isotipo de Enfoca.
     *
     * <p>Va en un endpoint aparte porque el registro normal recibe JSON y
     * multipart no puede convivir con @RequestBody en el mismo mapeo.
     */
    @PostMapping(value = "/registro-con-logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RegistroCreado registrarConLogo(@Valid @RequestPart("datos") SolicitudRegistro solicitud,
                                           @RequestPart(value = "logo", required = false)
                                           MultipartFile logo) {
        // Se valida el logo antes de crear la optica: si el archivo es
        // invalido, el registro falla completo y no queda una optica a medias.
        boolean conLogo = logo != null && !logo.isEmpty();
        if (conLogo) {
            servicioLogos.validar(logo);
        }
        RegistroCreado creado = registrar(solicitud);
        if (conLogo) {
            servicioLogos.guardar(creado.opticaId(), logo);
        }
        return creado;
    }

    public record SolicitudRegistro(
            @NotBlank(message = "El nombre de la optica es obligatorio")
            @Size(max = 150)
            String nombreOptica,

            @NotBlank(message = "El RUT de la empresa es obligatorio")
            String rutEmpresa,

            @NotBlank(message = "La direccion es obligatoria")
            @Size(max = 250)
            String direccion,

            @NotBlank(message = "La comuna es obligatoria")
            @Size(max = 100)
            String comuna,

            @Size(max = 30)
            String telefono,

            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "El color debe tener el formato #RRGGBB")
            String colorMarca,

            @NotBlank(message = "El nombre del administrador es obligatorio")
            @Size(max = 120)
            String adminNombre,

            @Email(message = "El correo del administrador no tiene un formato valido")
            @Size(max = 150)
            String adminEmail,

            /**
             * Opcional cuando se registra con Google: en ese caso la cuenta
             * se crea vinculada a Google y sin contrasena local.
             */
            @Size(min = 8, max = 72, message = "La contrasena debe tener al menos 8 caracteres")
            String adminPassword,

            /** ID token de Google. Si viene, se ignora adminPassword. */
            String googleIdToken
    ) {
    }

    public record RegistroCreado(Long opticaId, String nombre, String slug, int diasPrueba) {
    }
}
