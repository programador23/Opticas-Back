package cl.opticas.api.auth;

import cl.opticas.api.usuarios.Usuario;
import cl.opticas.api.opticas.Optica;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Principal autenticado. El opticaId viaja dentro del token y nunca se toma
 * desde parametros enviados por el cliente.
 */
public class UsuarioPrincipal implements UserDetails {

    private final Long id;
    private final Long opticaId;
    private final String opticaNombre;
    private final String opticaColor;
    private final String opticaLogoHash;
    private final String nombre;
    private final String email;
    private final String rol;
    private final String passwordHash;
    private final Long profesionalId;
    private final Long sucursalId;

    public UsuarioPrincipal(Long id, Long opticaId, String opticaNombre, String opticaColor,
                            String opticaLogoHash, String nombre, String email, String rol,
                            String passwordHash) {
        this(id, opticaId, opticaNombre, opticaColor, opticaLogoHash, nombre, email, rol,
                passwordHash, null, null);
    }

    public UsuarioPrincipal(Long id, Long opticaId, String opticaNombre, String opticaColor,
                            String opticaLogoHash, String nombre, String email, String rol,
                            String passwordHash, Long profesionalId) {
        this(id, opticaId, opticaNombre, opticaColor, opticaLogoHash, nombre, email, rol,
                passwordHash, profesionalId, null);
    }

    public UsuarioPrincipal(Long id, Long opticaId, String opticaNombre, String opticaColor,
                            String opticaLogoHash, String nombre, String email, String rol,
                            String passwordHash, Long profesionalId, Long sucursalId) {
        this.id = id;
        this.opticaId = opticaId;
        this.opticaNombre = opticaNombre;
        this.opticaColor = opticaColor;
        this.opticaLogoHash = opticaLogoHash;
        this.nombre = nombre;
        this.email = email;
        this.rol = rol;
        this.passwordHash = passwordHash;
        this.profesionalId = profesionalId;
        this.sucursalId = sucursalId;
    }

    /** Compatibilidad con llamadas que aun no indican color ni logo. */
    public UsuarioPrincipal(Long id, Long opticaId, String opticaNombre, String nombre,
                            String email, String rol, String passwordHash) {
        this(id, opticaId, opticaNombre, null, null, nombre, email, rol, passwordHash);
    }

    public static UsuarioPrincipal desde(Usuario usuario) {
        return desde(usuario, usuario.getOptica(), null);
    }

    /**
     * El master no tiene optica propia: se le asigna la optica activa elegida
     * al momento de generar el token.
     *
     * <p>El profesional de agenda se resuelve desde el usuario que atiende
     * (profesionales_agenda.usuario_id). Es nulo cuando el usuario no atiende
     * pacientes.
     */
    public static UsuarioPrincipal desde(Usuario usuario, Optica optica, Long profesionalId) {
        return new UsuarioPrincipal(
                usuario.getId(),
                optica == null ? null : optica.getId(),
                optica == null ? null : optica.getNombre(),
                optica == null ? null : optica.getColorMarca(),
                optica == null || !optica.tieneLogo() ? null : optica.getLogoHash(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol(),
                usuario.getPasswordHash(),
                profesionalId,
                usuario.getSucursalId()
        );
    }

    /** Copia el principal con otra sucursal activa, conservando el resto. */
    public UsuarioPrincipal conSucursal(Long nuevaSucursalId) {
        return new UsuarioPrincipal(id, opticaId, opticaNombre, opticaColor, opticaLogoHash,
                nombre, email, rol, passwordHash, profesionalId, nuevaSucursalId);
    }

    public Long getId() {
        return id;
    }

    public Long getOpticaId() {
        return opticaId;
    }

    public String getOpticaNombre() {
        return opticaNombre;
    }

    public String getOpticaColor() {
        return opticaColor;
    }

    public String getOpticaLogoHash() {
        return opticaLogoHash;
    }

    public String getNombre() {
        return nombre;
    }

    public String getEmail() {
        return email;
    }

    public String getRol() {
        return rol;
    }

    public boolean esAdmin() {
        return "ADMIN_OPTICA".equals(rol);
    }

    /** Tecnologo medico: opera su propia agenda y las recetas de sus pacientes. */
    public boolean esTecnologo() {
        return "TECNOLOGO".equals(rol);
    }

    /** Vendedor de mostrador: agenda, consulta el libro y cobra, sin anular. */
    public boolean esVendedor() {
        return "VENDEDOR".equals(rol);
    }

    public Long getProfesionalId() {
        return profesionalId;
    }

    /**
     * Sucursal activa de la sesion. El admin y el master pueden cambiarla sin
     * salir; el resto de los roles opera siempre en la que les asignaron.
     */
    public Long getSucursalId() {
        return sucursalId;
    }

    /** Solo admin de optica y master eligen sucursal. */
    public boolean puedeElegirSucursal() {
        return esAdmin() || esMaster();
    }

    /** Administrador de plataforma: opera sobre cualquier optica. */
    public boolean esMaster() {
        return "MASTER".equals(rol);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
