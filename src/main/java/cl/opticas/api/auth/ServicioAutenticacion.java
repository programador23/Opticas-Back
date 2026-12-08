package cl.opticas.api.auth;

import cl.opticas.api.agenda.Profesional;
import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.suscripciones.ServicioSuscripciones;
import cl.opticas.api.sucursales.Sucursal;
import cl.opticas.api.sucursales.SucursalRepositorio;
import cl.opticas.api.usuarios.Usuario;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServicioAutenticacion {

    private final UsuarioRepositorio usuarioRepositorio;
    private final OpticaRepositorio opticaRepositorio;
    private final ProfesionalRepositorio profesionalRepositorio;
    private final ServicioSuscripciones servicioSuscripciones;
    private final PasswordEncoder passwordEncoder;
    private final ServicioJwt servicioJwt;
    private final ServicioGoogle servicioGoogle;
    private final SucursalRepositorio sucursalRepositorio;

    public ServicioAutenticacion(UsuarioRepositorio usuarioRepositorio,
                                 OpticaRepositorio opticaRepositorio,
                                 ProfesionalRepositorio profesionalRepositorio,
                                 ServicioSuscripciones servicioSuscripciones,
                                 PasswordEncoder passwordEncoder,
                                 ServicioJwt servicioJwt,
                                 ServicioGoogle servicioGoogle,
                                 SucursalRepositorio sucursalRepositorio) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.opticaRepositorio = opticaRepositorio;
        this.profesionalRepositorio = profesionalRepositorio;
        this.servicioSuscripciones = servicioSuscripciones;
        this.passwordEncoder = passwordEncoder;
        this.servicioJwt = servicioJwt;
        this.servicioGoogle = servicioGoogle;
        this.sucursalRepositorio = sucursalRepositorio;
    }

    @Transactional(readOnly = true)
    public RespuestaLogin login(SolicitudLogin solicitud) {
        Usuario usuario = usuarioRepositorio.findByEmailIgnoreCase(solicitud.email().trim())
                .orElseThrow(() -> ApiException.solicitudInvalida("Correo o contrasena incorrectos"));

        if (!usuario.isActivo()) {
            throw ApiException.prohibido("La cuenta se encuentra deshabilitada");
        }
        if (usuario.getPasswordHash() == null) {
            // Cuenta creada solo con Google: no hay contrasena que comparar.
            throw ApiException.solicitudInvalida(
                    "Esta cuenta usa inicio de sesion con Google. Use el boton de Google.");
        }
        if (!passwordEncoder.matches(solicitud.password(), usuario.getPasswordHash())) {
            throw ApiException.solicitudInvalida("Correo o contrasena incorrectos");
        }

        if (esMaster(usuario)) {
            // El master no pertenece a una optica: entra sin tenant y luego
            // elige una desde el selector.
            return respuesta(UsuarioPrincipal.desde(usuario, null, null));
        }

        Optica optica = usuario.getOptica();
        if (optica == null || !optica.isActiva()) {
            throw ApiException.prohibido("La optica se encuentra deshabilitada");
        }
        if (!servicioSuscripciones.puedeOperar(optica.getId())) {
            throw ApiException.prohibido(
                    "La suscripcion de la optica esta vencida. Contacte al administrador de la plataforma.");
        }
        return respuesta(principalDe(usuario, optica));
    }

    /**
     * Login con Google. Solo entra una cuenta que ya existe: el alta de
     * opticas sigue siendo un flujo aparte con sus propios datos legales, asi
     * que un desconocido no puede crearse una optica desde aqui.
     *
     * <p>Si el usuario aun no tiene google_sub, se vincula en este momento.
     * Es seguro porque Google ya confirmo que el correo le pertenece.
     */
    @Transactional
    public RespuestaLogin loginConGoogle(String idToken) {
        ServicioGoogle.DatosGoogle datos = servicioGoogle.verificar(idToken);

        Usuario usuario = usuarioRepositorio.findByEmailIgnoreCase(datos.email().trim())
                .orElseThrow(() -> ApiException.solicitudInvalida(
                        "No existe una cuenta con ese correo. Registrese primero."));

        if (!usuario.isActivo()) {
            throw ApiException.prohibido("La cuenta se encuentra deshabilitada");
        }

        if (usuario.getGoogleSub() == null) {
            usuario.setGoogleSub(datos.sub());
            usuarioRepositorio.save(usuario);
        } else if (!usuario.getGoogleSub().equals(datos.sub())) {
            // El correo coincide pero la cuenta de Google es otra: puede ser
            // un correo reasignado. Se rechaza para no entregar la cuenta.
            throw ApiException.prohibido(
                    "Esta cuenta ya esta vinculada a otra cuenta de Google");
        }

        if (esMaster(usuario)) {
            return respuesta(UsuarioPrincipal.desde(usuario, null, null));
        }

        Optica optica = usuario.getOptica();
        if (optica == null || !optica.isActiva()) {
            throw ApiException.prohibido("La optica se encuentra deshabilitada");
        }
        if (!servicioSuscripciones.puedeOperar(optica.getId())) {
            throw ApiException.prohibido(
                    "La suscripcion de la optica esta vencida. Contacte al administrador de la plataforma.");
        }
        return respuesta(principalDe(usuario, optica));
    }

    /**
     * Emite un token nuevo para el master apuntando a la optica elegida.
     * El opticaId nunca se toma del cliente para otros roles.
     */
    @Transactional(readOnly = true)
    public RespuestaLogin cambiarOptica(UsuarioPrincipal principal, Long opticaId) {
        if (!principal.esMaster()) {
            throw ApiException.prohibido("Solo el administrador master puede cambiar de optica");
        }
        Usuario usuario = usuarioRepositorio.findById(principal.getId())
                .orElseThrow(() -> ApiException.noEncontrado("Usuario no encontrado"));
        if (!usuario.isActivo()) {
            throw ApiException.prohibido("La cuenta se encuentra deshabilitada");
        }
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        if (!optica.isActiva()) {
            throw ApiException.prohibido("La optica se encuentra deshabilitada");
        }
        return respuesta(principalDe(usuario, optica));
    }

    /**
     * Cambia la sucursal activa del admin o del master y devuelve un token
     * nuevo. El resto de los roles opera siempre en la sucursal asignada.
     */
    @Transactional(readOnly = true)
    public RespuestaLogin cambiarSucursal(UsuarioPrincipal principal, Long sucursalId) {
        if (!principal.puedeElegirSucursal()) {
            throw ApiException.prohibido(
                    "Solo el administrador puede cambiar de sucursal");
        }
        if (principal.getOpticaId() == null) {
            throw ApiException.solicitudInvalida(
                    "Seleccione una optica antes de elegir sucursal");
        }
        Sucursal sucursal = sucursalRepositorio.findById(sucursalId)
                .orElseThrow(() -> ApiException.noEncontrado("Sucursal no encontrada"));
        if (!sucursal.getOpticaId().equals(principal.getOpticaId())) {
            throw ApiException.prohibido("La sucursal no pertenece a su optica");
        }
        if (!sucursal.isActiva()) {
            throw ApiException.prohibido("La sucursal se encuentra deshabilitada");
        }
        return respuesta(principal.conSucursal(sucursalId));
    }

    /**
     * Cambia la contrasena del propio usuario. Exige la contrasena actual:
     * un token robado no basta para apropiarse de la cuenta.
     *
     * <p>Es la unica via para el master, que no pertenece a ninguna optica y
     * por lo tanto no puede usar el endpoint de administracion de usuarios.
     */
    @Transactional
    public void cambiarPasswordPropia(UsuarioPrincipal principal, String passwordActual,
                                      String passwordNueva) {
        Usuario usuario = usuarioRepositorio.findById(principal.getId())
                .orElseThrow(() -> ApiException.noEncontrado("Usuario no encontrado"));
        if (!usuario.isActivo()) {
            throw ApiException.prohibido("La cuenta se encuentra deshabilitada");
        }
        if (usuario.getPasswordHash() == null) {
            throw ApiException.solicitudInvalida(
                    "Esta cuenta no tiene contrasena: ingresa con Google.");
        }
        if (!passwordEncoder.matches(passwordActual, usuario.getPasswordHash())) {
            throw ApiException.solicitudInvalida("La contrasena actual no es correcta");
        }
        if (passwordEncoder.matches(passwordNueva, usuario.getPasswordHash())) {
            throw ApiException.solicitudInvalida(
                    "La contrasena nueva debe ser distinta de la actual");
        }
        usuario.setPasswordHash(passwordEncoder.encode(passwordNueva));
        usuarioRepositorio.save(usuario);
    }

    /**
     * Resuelve el profesional de agenda del usuario. El vinculo vive en
     * profesionales_agenda.usuario_id: un usuario atiende con un profesional o
     * no atiende. El master nunca atiende.
     */
    private UsuarioPrincipal principalDe(Usuario usuario, Optica optica) {
        Long profesionalId = profesionalRepositorio.findByUsuarioId(usuario.getId())
                .map(Profesional::getId)
                .orElse(null);
        return UsuarioPrincipal.desde(usuario, optica, profesionalId);
    }

    private boolean esMaster(Usuario usuario) {
        return "MASTER".equals(usuario.getRol());
    }

    private RespuestaLogin respuesta(UsuarioPrincipal principal) {
        return new RespuestaLogin(
                servicioJwt.generar(principal),
                "Bearer",
                servicioJwt.getMinutosExpiracion() * 60,
                new DatosSesion(
                        principal.getId(),
                        principal.getNombre(),
                        principal.getEmail(),
                        principal.getRol(),
                        principal.getOpticaId(),
                        principal.getOpticaNombre(),
                        principal.getOpticaColor(),
                        principal.getOpticaLogoHash(),
                        principal.getProfesionalId(),
                        principal.getSucursalId()
                )
        );
    }

    public record SolicitudLogin(String email, String password) {
    }

    public record DatosSesion(Long usuarioId, String nombre, String email, String rol,
                              Long opticaId, String opticaNombre, String opticaColor,
                              String opticaLogoHash, Long profesionalId, Long sucursalId) {
    }

    public record RespuestaLogin(String token, String tipo, long expiraEnSegundos, DatosSesion sesion) {
    }
}