package cl.opticas.api.opticas;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.Rut;
import cl.opticas.api.comun.TipoCorrelativo;
import cl.opticas.api.agenda.CitaRepositorio;
import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.auth.ServicioGoogle;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.clinica.AtencionClinicaRepositorio;
import cl.opticas.api.correlativos.CorrelativoRepositorio;
import cl.opticas.api.dte.CertificadoEmisorRepositorio;
import cl.opticas.api.dte.DatosTributariosRepositorio;
import cl.opticas.api.dte.DocumentoTributarioRepositorio;
import cl.opticas.api.dte.FolioCafRepositorio;
import cl.opticas.api.opticas.dto.OpticaDto;
import cl.opticas.api.opticas.dto.SolicitudActualizacionOptica;
import cl.opticas.api.opticas.dto.SolicitudOptica;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.PagoRepositorio;
import cl.opticas.api.pagos.PagoSuscripcionRepositorio;
import cl.opticas.api.productos.ProductoRepositorio;
import cl.opticas.api.recetas.RecetaRepositorio;
import cl.opticas.api.suscripciones.PlanHistorialRepositorio;
import cl.opticas.api.suscripciones.ServicioSuscripciones;
import cl.opticas.api.suscripciones.SuscripcionRepositorio;
import cl.opticas.api.suscripciones.dto.SuscripcionDto;
import cl.opticas.api.sucursales.ServicioSucursales;
import cl.opticas.api.sucursales.Sucursal;
import cl.opticas.api.sucursales.SucursalRepositorio;
import cl.opticas.api.usuarios.Usuario;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class ServicioOpticas {

    private static final String COLOR_MARCA_POR_DEFECTO = "#254EEB";

    /** Plan con el que arranca la prueba gratuita de una optica nueva. */
    private static final String PLAN_POR_DEFECTO = "BASICO";

    private final OpticaRepositorio opticaRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final CorrelativoRepositorio correlativoRepositorio;
    private final ServicioSuscripciones servicioSuscripciones;
    private final ServicioSucursales servicioSucursales;
    private final SucursalRepositorio sucursalRepositorio;
    private final RecetaRepositorio recetaRepositorio;
    private final AtencionClinicaRepositorio atencionRepositorio;
    private final CitaRepositorio citaRepositorio;
    private final OrdenRepositorio ordenRepositorio;
    private final PagoRepositorio pagoRepositorio;
    private final DocumentoTributarioRepositorio documentosTributariosRepositorio;
    private final FolioCafRepositorio folioCafRepositorio;
    private final CertificadoEmisorRepositorio certificadoEmisorRepositorio;
    private final DatosTributariosRepositorio datosTributariosRepositorio;
    private final PagoSuscripcionRepositorio pagoSuscripcionRepositorio;
    private final PlanHistorialRepositorio planHistorialRepositorio;
    private final SuscripcionRepositorio suscripcionRepositorio;
    private final ProfesionalRepositorio profesionalRepositorio;
    private final ClienteRepositorio clienteRepositorio;
    private final ProductoRepositorio productoRepositorio;
    private final PasswordEncoder passwordEncoder;
    private final ServicioGoogle servicioGoogle;

    public ServicioOpticas(OpticaRepositorio opticaRepositorio,
                           UsuarioRepositorio usuarioRepositorio,
                           CorrelativoRepositorio correlativoRepositorio,
                           ServicioSuscripciones servicioSuscripciones,
                           ServicioSucursales servicioSucursales,
                           SucursalRepositorio sucursalRepositorio,
                           RecetaRepositorio recetaRepositorio,
                           AtencionClinicaRepositorio atencionRepositorio,
                           CitaRepositorio citaRepositorio,
                           OrdenRepositorio ordenRepositorio,
                           PagoRepositorio pagoRepositorio,
                           DocumentoTributarioRepositorio documentosTributariosRepositorio,
                           FolioCafRepositorio folioCafRepositorio,
                           CertificadoEmisorRepositorio certificadoEmisorRepositorio,
                           DatosTributariosRepositorio datosTributariosRepositorio,
                           PagoSuscripcionRepositorio pagoSuscripcionRepositorio,
                           PlanHistorialRepositorio planHistorialRepositorio,
                           SuscripcionRepositorio suscripcionRepositorio,
                           ProfesionalRepositorio profesionalRepositorio,
                           ClienteRepositorio clienteRepositorio,
                           ProductoRepositorio productoRepositorio,
                           PasswordEncoder passwordEncoder,
                           ServicioGoogle servicioGoogle) {
        this.opticaRepositorio = opticaRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.correlativoRepositorio = correlativoRepositorio;
        this.servicioSuscripciones = servicioSuscripciones;
        this.servicioSucursales = servicioSucursales;
        this.sucursalRepositorio = sucursalRepositorio;
        this.recetaRepositorio = recetaRepositorio;
        this.atencionRepositorio = atencionRepositorio;
        this.citaRepositorio = citaRepositorio;
        this.ordenRepositorio = ordenRepositorio;
        this.pagoRepositorio = pagoRepositorio;
        this.documentosTributariosRepositorio = documentosTributariosRepositorio;
        this.folioCafRepositorio = folioCafRepositorio;
        this.certificadoEmisorRepositorio = certificadoEmisorRepositorio;
        this.datosTributariosRepositorio = datosTributariosRepositorio;
        this.pagoSuscripcionRepositorio = pagoSuscripcionRepositorio;
        this.planHistorialRepositorio = planHistorialRepositorio;
        this.suscripcionRepositorio = suscripcionRepositorio;
        this.profesionalRepositorio = profesionalRepositorio;
        this.clienteRepositorio = clienteRepositorio;
        this.productoRepositorio = productoRepositorio;
        this.passwordEncoder = passwordEncoder;
        this.servicioGoogle = servicioGoogle;
    }

    @Transactional(readOnly = true)
    public List<OpticaDto> listar() {
        Map<Long, SuscripcionDto> suscripciones = servicioSuscripciones.vigentesPorOptica();
        return opticaRepositorio.findAllByOrderByNombreAsc().stream()
                .map(optica -> mapear(optica, suscripciones.get(optica.getId())))
                .toList();
    }

    @Transactional
    public OpticaDto crear(SolicitudOptica solicitud) {
        String rut = validarRut(solicitud.rutEmpresa());
        if (opticaRepositorio.existsByRutEmpresa(rut)) {
            throw ApiException.conflicto("Ya existe una optica con el RUT " + Rut.formatear(rut));
        }
        // Con Google la identidad la confirma el proveedor: se usa su correo
        // verificado y no se exige contrasena local.
        ServicioGoogle.DatosGoogle google = solicitud.googleIdToken() == null
                || solicitud.googleIdToken().isBlank()
                ? null
                : servicioGoogle.verificar(solicitud.googleIdToken());
        if (google == null && (solicitud.administradorPassword() == null
                || solicitud.administradorPassword().isBlank())) {
            throw ApiException.solicitudInvalida("La contrasena del administrador es obligatoria");
        }
        String email = (google != null ? google.email() : solicitud.administradorEmail())
                .trim().toLowerCase();
        if (usuarioRepositorio.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflicto("Ya existe un usuario con el correo " + email);
        }

        Optica optica = new Optica();
        optica.setNombre(solicitud.nombre().trim());
        optica.setSlug(opticaRepositorio.generarSlug(optica.getNombre()));
        optica.setRutEmpresa(rut);
        optica.setDireccion(solicitud.direccion().trim());
        optica.setComuna(solicitud.comuna().trim());
        optica.setTelefono(limpiar(solicitud.telefono()));
        optica.setColorMarca(colorMarca(solicitud.colorMarca()));
        optica.setActiva(true);
        Optica guardada = opticaRepositorio.save(optica);

        Usuario administrador = new Usuario();
        administrador.setOptica(guardada);
        administrador.setNombre(solicitud.administradorNombre().trim());
        administrador.setEmail(email);
        administrador.setPasswordHash(google != null
                ? null
                : passwordEncoder.encode(solicitud.administradorPassword()));
        if (google != null) {
            administrador.setGoogleSub(google.sub());
        }
        administrador.setRol("ADMIN_OPTICA");
        administrador.setActivo(true);
        usuarioRepositorio.save(administrador);

        // Toda optica nace con su casa matriz, que hereda la direccion.
        Sucursal matriz = servicioSucursales.crearMatriz(guardada);

        // Los correlativos son por sucursal: cada local lleva su numeracion.
        correlativoRepositorio.asegurar(matriz.getId(), TipoCorrelativo.FOLIO_LIBRO.name());
        correlativoRepositorio.asegurar(matriz.getId(), TipoCorrelativo.NUMERO_ORDEN.name());

        // Arranca con el periodo de prueba gratuito.
        servicioSuscripciones.iniciarPrueba(guardada.getId(), PLAN_POR_DEFECTO);

        return mapear(guardada);
    }

    @Transactional
    public OpticaDto actualizar(Long id, SolicitudActualizacionOptica solicitud) {
        Optica optica = opticaRepositorio.findById(id)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        String rut = validarRut(solicitud.rutEmpresa());
        if (!rut.equals(optica.getRutEmpresa())) {
            opticaRepositorio.findByRutEmpresa(rut).ifPresent(existente -> {
                throw ApiException.conflicto("Ya existe una optica con el RUT " + Rut.formatear(rut));
            });
        }
        optica.setNombre(solicitud.nombre().trim());
        optica.setRutEmpresa(rut);
        optica.setDireccion(solicitud.direccion().trim());
        optica.setComuna(solicitud.comuna().trim());
        optica.setTelefono(limpiar(solicitud.telefono()));
        optica.setColorMarca(colorMarca(solicitud.colorMarca()));
        optica.setActiva(solicitud.activa());
        return mapear(opticaRepositorio.save(optica));
    }

    @Transactional(readOnly = true)
    public OpticaDto obtener(Long id) {
        return mapear(opticaRepositorio.findById(id)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada")));
    }

    @Transactional(readOnly = true)
    public EnlaceAgenda enlace(Long opticaId) {
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        return new EnlaceAgenda(optica.getSlug());
    }

    @Transactional(readOnly = true)
    public Long idDeSlugActivo(String slug) {
        return opticaRepositorio.findBySlugAndActivaTrue(slug)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"))
                .getId();
    }

    public record EnlaceAgenda(String slug) {}

    /**
     * Elimina una optica y todos sus datos. Es irreversible.
     *
     * <p>Se rechaza cuando la optica tiene registros clinicos (atenciones o
     * recetas): la Ley 20.584 exige conservar la ficha clinica. En ese caso
     * hay que desactivarla, que conserva todo.
     *
     * <p>El borrado va en orden inverso a las claves foraneas, dentro de una
     * sola transaccion. La auditoria no se toca: es inmutable por diseno y sus
     * filas quedan como evidencia.
     */
    @Transactional
    public void eliminar(Long opticaId) {
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));

        long atenciones = atencionRepositorio.countByOpticaId(opticaId);
        long recetas = recetaRepositorio.countByOpticaId(opticaId);
        if (atenciones > 0 || recetas > 0) {
            throw ApiException.conflicto(
                    "La optica tiene " + atenciones + " atenciones clinicas y " + recetas
                            + " recetas. La ley exige conservar la ficha clinica: "
                            + "desactive la optica en lugar de eliminarla.");
        }

        // Orden inverso a las FK. Cada tabla hija antes que su padre.
        //
        // Las tablas que apuntan a `ordenes` sin cascada (pagos y documentos
        // tributarios) van primero: borrar la orden antes rompe la clave
        // foranea. Los usuarios se borran antes que las sucursales porque
        // `usuarios.sucursal_id` las referencia.
        //
        // `citas`, `atenciones_clinicas` y `recetas` forman un ciclo de FK
        // (citas.receta_id, recetas.atencion_id, atenciones.cita_id). Las dos
        // ultimas estan vacias por la validacion de arriba, asi que basta con
        // borrar las citas primero para romper el ciclo.
        documentosTributariosRepositorio.deleteByOpticaId(opticaId);
        pagoRepositorio.deleteByOpticaId(opticaId);
        citaRepositorio.deleteByOpticaId(opticaId);
        atencionRepositorio.deleteByOpticaId(opticaId);
        recetaRepositorio.deleteByOpticaId(opticaId);
        ordenRepositorio.deleteByOpticaId(opticaId);
        pagoSuscripcionRepositorio.deleteByOpticaId(opticaId);
        suscripcionRepositorio.deleteByOpticaId(opticaId);
        profesionalRepositorio.deleteByOpticaId(opticaId);
        correlativoRepositorio.deleteBySucursalOpticaId(opticaId);
        clienteRepositorio.deleteByOpticaId(opticaId);
        productoRepositorio.deleteByOpticaId(opticaId);
        // El historial de planes es global y referencia al usuario: se
        // desvincula antes de borrarlo, o la FK impide eliminar la optica.
        planHistorialRepositorio.desvincularUsuariosDeOptica(opticaId);
        usuarioRepositorio.deleteByOpticaId(opticaId);
        sucursalRepositorio.deleteByOpticaId(opticaId);
        // Configuracion tributaria: referencia a la optica y no cuelga de
        // ninguna otra tabla, pero sin borrarla la optica no se puede eliminar.
        folioCafRepositorio.deleteByOpticaId(opticaId);
        certificadoEmisorRepositorio.deleteByOpticaId(opticaId);
        datosTributariosRepositorio.deleteByOpticaId(opticaId);
        opticaRepositorio.delete(optica);
    }

    private OpticaDto mapear(Optica optica) {
        return mapear(optica, null);
    }

    private OpticaDto mapear(Optica optica, SuscripcionDto suscripcion) {
        return OpticaDto.de(optica, Rut.formatear(optica.getRutEmpresa()), suscripcion);
    }

    private String validarRut(String rut) {
        String normalizado = Rut.normalizar(rut);
        if (normalizado == null || !Rut.esValido(normalizado)) {
            throw ApiException.solicitudInvalida("El RUT de la empresa no es valido");
        }
        return normalizado;
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    /** Normaliza el color de marca a #RRGGBB en mayusculas; sin valor usa el azul de Enfoca. */
    private String colorMarca(String valor) {
        if (valor == null || valor.isBlank()) {
            return COLOR_MARCA_POR_DEFECTO;
        }
        return valor.trim().toUpperCase();
    }
}
