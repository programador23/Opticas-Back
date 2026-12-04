package cl.opticas.api.recetas;

import cl.opticas.api.agenda.Profesional;
import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoReceta;
import cl.opticas.api.comun.Rut;
import cl.opticas.api.comun.TipoCorrelativo;
import cl.opticas.api.correlativos.ServicioCorrelativos;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.recetas.dto.FiltroLibroRecetas;
import cl.opticas.api.recetas.dto.RecetaDto;
import cl.opticas.api.recetas.dto.SolicitudReceta;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ServicioRecetas {

    private final RecetaRepositorio recetaRepositorio;
    private final ClienteRepositorio clienteRepositorio;
    private final OpticaRepositorio opticaRepositorio;
    private final ProfesionalRepositorio profesionalRepositorio;
    private final ServicioCorrelativos correlativos;

    public ServicioRecetas(RecetaRepositorio recetaRepositorio,
                           ClienteRepositorio clienteRepositorio,
                           OpticaRepositorio opticaRepositorio,
                           ProfesionalRepositorio profesionalRepositorio,
                           ServicioCorrelativos correlativos) {
        this.recetaRepositorio = recetaRepositorio;
        this.clienteRepositorio = clienteRepositorio;
        this.opticaRepositorio = opticaRepositorio;
        this.profesionalRepositorio = profesionalRepositorio;
        this.correlativos = correlativos;
    }

    /** Nombre del profesional, para filtrar el libro del tecnologo. */
    @Transactional(readOnly = true)
    public String nombreProfesional(Long opticaId, Long profesionalId) {
        return profesionalRepositorio.findByIdAndOpticaId(profesionalId, opticaId)
                .map(Profesional::getNombre)
                .orElseThrow(() -> ApiException.noEncontrado("Profesional no encontrado"));
    }

    /**
     * Registra una receta completa (con folio) emitida por el tecnologo.
     * A diferencia del flujo de meson, no pasa por BORRADOR: el tecnologo
     * atiende al paciente y emite la receta en el mismo acto.
     *
     * <p>El profesional emisor se toma del token, no del cuerpo: un tecnologo
     * no puede emitir recetas a nombre de otro.
     */
    @Transactional
    public RecetaDto emitir(Long opticaId, Long profesionalId, SolicitudReceta solicitud) {
        Profesional profesional = profesionalRepositorio
                .findByIdAndOpticaId(profesionalId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Profesional no encontrado"));

        Cliente cliente = clienteRepositorio
                .findByIdAndOpticaId(solicitud.clienteId(), opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado en esta optica"));

        if (solicitud.profesionalRut() != null && !solicitud.profesionalRut().isBlank()
                && !Rut.esValido(solicitud.profesionalRut())) {
            throw ApiException.solicitudInvalida("El RUT del profesional no es valido");
        }
        ValidacionReceta.validar(solicitud);

        Receta receta = new Receta();
        receta.setOpticaId(opticaId);
        receta.setClienteId(cliente.getId());
        receta.setAtencionId(solicitud.atencionId());
        receta.setFechaEmision(solicitud.fechaEmision());
        receta.setFechaDespacho(solicitud.fechaDespacho() == null
                ? LocalDate.now() : solicitud.fechaDespacho());
        // El emisor siempre es el profesional del token.
        receta.setProfesionalNombre(profesional.getNombre());
        receta.setProfesionalRut(Rut.normalizar(solicitud.profesionalRut()));
        receta.setTipoUso(solicitud.tipoUso().name());
        receta.setOdEsfera(solicitud.odEsfera());
        receta.setOdCilindro(solicitud.odCilindro());
        receta.setOdEje(solicitud.odEje());
        receta.setOdAdicion(solicitud.odAdicion());
        receta.setOdDp(solicitud.odDp());
        receta.setOdAltura(solicitud.odAltura());
        receta.setOiEsfera(solicitud.oiEsfera());
        receta.setOiCilindro(solicitud.oiCilindro());
        receta.setOiEje(solicitud.oiEje());
        receta.setOiAdicion(solicitud.oiAdicion());
        receta.setOiDp(solicitud.oiDp());
        receta.setOiAltura(solicitud.oiAltura());
        receta.setEstado(EstadoReceta.VIGENTE.name());
        receta.setFolioLibro(correlativos.siguiente(opticaId, TipoCorrelativo.FOLIO_LIBRO));
        return RecetaDto.de(recetaRepositorio.save(receta), cliente);
    }

    /**
     * Crea la receta en estado BORRADOR: aun no ocupa folio del Libro MINSAL.
     * El folio se asigna de forma atomica al confirmar la venta.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Receta crearBorrador(Long opticaId, SolicitudReceta solicitud) {
        Cliente cliente = clienteRepositorio.findByIdAndOpticaId(solicitud.clienteId(), opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado en esta optica"));

        if (solicitud.profesionalRut() != null && !solicitud.profesionalRut().isBlank()
                && !Rut.esValido(solicitud.profesionalRut())) {
            throw ApiException.solicitudInvalida("El RUT del profesional no es valido");
        }

        ValidacionReceta.validar(solicitud);

        Receta receta = new Receta();
        receta.setOpticaId(opticaId);
        receta.setClienteId(cliente.getId());
        receta.setAtencionId(solicitud.atencionId());
        receta.setFechaEmision(solicitud.fechaEmision());
        receta.setFechaDespacho(solicitud.fechaDespacho() == null ? LocalDate.now() : solicitud.fechaDespacho());
        receta.setProfesionalNombre(solicitud.profesionalNombre().trim());
        receta.setProfesionalRut(Rut.normalizar(solicitud.profesionalRut()));
        receta.setTipoUso(solicitud.tipoUso().name());
        receta.setOdEsfera(solicitud.odEsfera());
        receta.setOdCilindro(solicitud.odCilindro());
        receta.setOdEje(solicitud.odEje());
        receta.setOdAdicion(solicitud.odAdicion());
        receta.setOdDp(solicitud.odDp());
        receta.setOdAltura(solicitud.odAltura());
        receta.setOiEsfera(solicitud.oiEsfera());
        receta.setOiCilindro(solicitud.oiCilindro());
        receta.setOiEje(solicitud.oiEje());
        receta.setOiAdicion(solicitud.oiAdicion());
        receta.setOiDp(solicitud.oiDp());
        receta.setOiAltura(solicitud.oiAltura());
        receta.setEstado(EstadoReceta.BORRADOR.name());
        return recetaRepositorio.save(receta);
    }

    /** Asigna el folio correlativo y deja la receta VIGENTE (uso transaccional). */
    @Transactional(propagation = Propagation.MANDATORY)
    public Receta asignarFolio(Receta receta, long folio, LocalDate fechaDespacho) {
        receta.setFolioLibro(folio);
        receta.setFechaDespacho(fechaDespacho == null ? LocalDate.now() : fechaDespacho);
        receta.setEstado(EstadoReceta.VIGENTE.name());
        return recetaRepositorio.save(receta);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Receta obtenerParaOptica(Long id, Long opticaId) {
        return recetaRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Receta no encontrada"));
    }

    @Transactional(readOnly = true)
    public RecetaDto obtener(Long id, Long opticaId) {
        Receta receta = obtenerParaOptica(id, opticaId);
        Cliente cliente = clienteRepositorio.findById(receta.getClienteId()).orElse(null);
        return RecetaDto.de(receta, cliente);
    }

    @Transactional(readOnly = true)
    public List<RecetaDto> historialCliente(Long clienteId, Long opticaId) {
        List<Receta> recetas = recetaRepositorio.findByClienteIdAndOpticaIdOrderByIdDesc(clienteId, opticaId);
        return mapear(recetas);
    }

    @Transactional(readOnly = true)
    public List<RecetaDto> vigentesCliente(Long clienteId, Long opticaId) {
        return mapear(recetaRepositorio.vigentesDeCliente(opticaId, clienteId));
    }

    /** Libro de Recetas: solo registros con folio (VIGENTE / ANULADA). */
    @Transactional(readOnly = true)
    public Page<RecetaDto> libro(Long opticaId, FiltroLibroRecetas filtro, Pageable pageable) {
        return libro(opticaId, filtro, pageable, null);
    }

    /**
     * Libro filtrado por profesional. El tecnologo solo ve las recetas que
     * emitio el, no las del resto de la optica.
     */
    @Transactional(readOnly = true)
    public Page<RecetaDto> libro(Long opticaId, FiltroLibroRecetas filtro, Pageable pageable,
                                 String profesionalNombre) {
        Page<Receta> pagina = recetaRepositorio.findAll(
                especificacion(opticaId, filtro, profesionalNombre), pageable);
        Map<Long, Cliente> clientes = cargarClientes(pagina.getContent());
        return pagina.map(receta -> RecetaDto.de(receta, clientes.get(receta.getClienteId())));
    }

    @Transactional(readOnly = true)
    public List<RecetaDto> libroCompleto(Long opticaId, FiltroLibroRecetas filtro) {
        return libroCompleto(opticaId, filtro, null);
    }

    @Transactional(readOnly = true)
    public List<RecetaDto> libroCompleto(Long opticaId, FiltroLibroRecetas filtro,
                                         String profesionalNombre) {
        List<Receta> recetas = recetaRepositorio.findAll(
                especificacion(opticaId, filtro, profesionalNombre));
        return mapear(recetas);
    }

    /** Anulacion controlada: conserva el folio y exige motivo escrito. */
    @Transactional
    public RecetaDto anular(Long id, Long opticaId, Long usuarioId, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw ApiException.solicitudInvalida("Debe registrar el motivo de anulacion");
        }
        Receta receta = obtenerParaOptica(id, opticaId);
        if (EstadoReceta.ANULADA.name().equals(receta.getEstado())) {
            throw ApiException.conflicto("La receta ya se encuentra anulada");
        }
        if (EstadoReceta.BORRADOR.name().equals(receta.getEstado())) {
            throw ApiException.conflicto("Una receta sin folio asignado no puede anularse");
        }
        receta.setEstado(EstadoReceta.ANULADA.name());
        receta.setMotivoAnulacion(motivo.trim());
        receta.setAnuladaEn(LocalDateTime.now());
        receta.setAnuladaPor(usuarioId);
        recetaRepositorio.save(receta);
        Cliente cliente = clienteRepositorio.findById(receta.getClienteId()).orElse(null);
        return RecetaDto.de(receta, cliente);
    }

    @Transactional(readOnly = true)
    public Optica optica(Long opticaId) {
        return opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
    }

    private List<RecetaDto> mapear(List<Receta> recetas) {
        Map<Long, Cliente> clientes = cargarClientes(recetas);
        return recetas.stream()
                .map(receta -> RecetaDto.de(receta, clientes.get(receta.getClienteId())))
                .toList();
    }

    private Map<Long, Cliente> cargarClientes(List<Receta> recetas) {
        List<Long> ids = recetas.stream()
                .map(Receta::getClienteId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return clienteRepositorio.findAllById(ids).stream()
                .collect(Collectors.toMap(Cliente::getId, Function.identity()));
    }

    private Specification<Receta> especificacion(Long opticaId, FiltroLibroRecetas filtro) {
        return especificacion(opticaId, filtro, null);
    }

    /**
     * @param profesionalNombre cuando no es nulo, limita el libro a las recetas
     *                          emitidas por ese profesional. Es el filtro que
     *                          usa el tecnologo para ver solo sus pacientes.
     */
    private Specification<Receta> especificacion(Long opticaId, FiltroLibroRecetas filtro,
                                                 String profesionalNombre) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.equal(root.get("opticaId"), opticaId));
            condiciones.add(cb.notEqual(root.get("estado"), EstadoReceta.BORRADOR.name()));

            if (profesionalNombre != null && !profesionalNombre.isBlank()) {
                condiciones.add(cb.equal(cb.lower(cb.trim(root.get("profesionalNombre"))),
                        profesionalNombre.trim().toLowerCase()));
            }

            if (filtro != null) {
                if (filtro.folio() != null) {
                    condiciones.add(cb.equal(root.get("folioLibro"), filtro.folio()));
                }
                if (filtro.estado() != null && !filtro.estado().isBlank()) {
                    condiciones.add(cb.equal(root.get("estado"), filtro.estado()));
                }
                if (filtro.desde() != null) {
                    condiciones.add(cb.greaterThanOrEqualTo(root.get("fechaEmision"), filtro.desde()));
                }
                if (filtro.hasta() != null) {
                    condiciones.add(cb.lessThanOrEqualTo(root.get("fechaEmision"), filtro.hasta()));
                }
                if (filtro.texto() != null && !filtro.texto().isBlank()) {
                    String patron = "%" + filtro.texto().trim().toLowerCase() + "%";
                    var subquery = query.subquery(Long.class);
                    var cliente = subquery.from(Cliente.class);
                    subquery.select(cliente.get("id")).where(cb.and(
                            cb.equal(cliente.get("opticaId"), opticaId),
                            cb.or(
                                    cb.like(cb.lower(cliente.get("nombreCompleto")), patron),
                                    cb.like(cb.lower(cliente.get("rut")), patron)
                            )
                    ));
                    condiciones.add(cb.or(
                            root.get("clienteId").in(subquery),
                            cb.like(cb.lower(root.get("profesionalNombre")), patron)
                    ));
                }
            }
            query.orderBy(cb.desc(root.get("folioLibro")));
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
    }
}
