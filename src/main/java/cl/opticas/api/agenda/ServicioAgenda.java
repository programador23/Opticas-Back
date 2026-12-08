package cl.opticas.api.agenda;

import cl.opticas.api.agenda.dto.CitaDto;
import cl.opticas.api.agenda.dto.SolicitudCita;
import cl.opticas.api.agenda.dto.SolicitudReservaPublica;
import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.recetas.RecetaRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoCita;
import cl.opticas.api.comun.Rut;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
public class ServicioAgenda {

    private final CitaRepositorio citaRepositorio;
    private final ServicioProfesionales profesionales;
    private final ClienteRepositorio clientes;
    private final RecetaRepositorio recetas;

    public ServicioAgenda(CitaRepositorio citaRepositorio, ServicioProfesionales profesionales,
                          ClienteRepositorio clientes, RecetaRepositorio recetas) {
        this.citaRepositorio = citaRepositorio;
        this.profesionales = profesionales;
        this.clientes = clientes;
        this.recetas = recetas;
    }

    @Transactional(readOnly = true)
    public List<CitaDto> delDia(Long opticaId, Long sucursalId, LocalDate fecha, String profesional) {
        LocalDate dia = fecha == null ? LocalDate.now(ServicioProfesionales.ZONA) : fecha;
        return buscarRango(opticaId, sucursalId, dia, 1, profesional)
                .stream().map(CitaDto::de).toList();
    }

    @Transactional(readOnly = true)
    public List<CitaDto> deSemana(Long opticaId, Long sucursalId, LocalDate desde, String profesional) {
        LocalDate inicio = desde == null ? LocalDate.now(ServicioProfesionales.ZONA) : desde;
        return buscarRango(opticaId, sucursalId, inicio, 7, profesional)
                .stream().map(CitaDto::de).toList();
    }

    /** Nombre del profesional, para filtrar la agenda del tecnologo. */
    @Transactional(readOnly = true)
    public String nombreProfesional(Long opticaId, Long profesionalId) {
        return profesionales.obtener(opticaId, profesionalId, false).getNombre();
    }

    private List<Cita> buscarRango(Long opticaId, Long sucursalId, LocalDate inicio, int dias,
                                   String profesional) {
        String filtro = vacio(profesional);
        return filtro == null
                ? citaRepositorio.delRango(opticaId, sucursalId, inicio.atStartOfDay(),
                        inicio.plusDays(dias).atStartOfDay())
                : citaRepositorio.delRangoPorProfesional(opticaId, sucursalId,
                        inicio.atStartOfDay(), inicio.plusDays(dias).atStartOfDay(), filtro);
    }

    @Transactional
    public CitaDto crear(Long opticaId, Long sucursalId, SolicitudCita solicitud) {
        profesionales.bloquear(opticaId, false);
        Profesional profesional = profesionales.obtener(opticaId, solicitud.profesionalId(), true);
        validarReferencias(opticaId, solicitud);
        profesionales.validarTurno(profesional, solicitud.inicio(), solicitud.fin(), null);
        Cita cita = new Cita();
        cita.setOpticaId(opticaId);
        cita.setSucursalId(sucursalId);
        aplicar(cita, solicitud, profesional);
        return CitaDto.de(citaRepositorio.save(cita));
    }

    @Transactional
    public CitaDto actualizar(Long id, Long opticaId, SolicitudCita solicitud) {
        profesionales.bloquear(opticaId, false);
        Cita cita = citaRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cita no encontrada"));
        Profesional profesional = profesionales.obtener(opticaId, solicitud.profesionalId(), true);
        validarReferencias(opticaId, solicitud);
        profesionales.validarTurno(profesional, solicitud.inicio(), solicitud.fin(), id);
        aplicar(cita, solicitud, profesional);
        return CitaDto.de(citaRepositorio.save(cita));
    }

    @Transactional
    public CitaDto cambiarEstado(Long id, Long opticaId, EstadoCita estado) {
        if (estado == null) {
            throw ApiException.solicitudInvalida("Debe indicar el estado de la cita");
        }
        profesionales.bloquear(opticaId, false);
        Cita cita = citaRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cita no encontrada"));
        if (cita.getEstado() == EstadoCita.CANCELADA && estado != EstadoCita.CANCELADA) {
            if (cita.getProfesionalId() == null)
                throw ApiException.conflicto("Asigne un profesional antes de reactivar la cita");
            Profesional profesional = profesionales.obtener(opticaId, cita.getProfesionalId(), true);
            profesionales.validarTurno(profesional, cita.getInicio(), cita.getFin(), id);
        }
        cita.setEstado(estado);
        return CitaDto.de(citaRepositorio.save(cita));
    }

    @Transactional
    public ReservaCreada reservar(Long opticaId, Long sucursalId, SolicitudReservaPublica solicitud) {
        profesionales.bloquear(opticaId, true);
        Profesional p = profesionales.obtener(opticaId, solicitud.profesionalId(), true);
        String rut = solicitud.pacienteRut();
        if (rut != null && !rut.isBlank() && !Rut.esValido(rut))
            throw ApiException.solicitudInvalida("RUT invalido");
        profesionales.validarFecha(solicitud.fecha());
        LocalDateTime inicio = solicitud.fecha().atTime(LocalTime.parse(solicitud.hora()));
        LocalDateTime fin = inicio.plusMinutes(p.getDuracionMinutos());
        profesionales.validarTurno(p, inicio, fin, null);
        Cita cita = new Cita();
        cita.setOpticaId(opticaId);
        cita.setSucursalId(sucursalId);
        cita.setProfesionalId(p.getId());
        cita.setProfesionalNombre(p.getNombre());
        cita.setPacienteNombre(solicitud.pacienteNombre().trim());
        cita.setPacienteRut(rut == null || rut.isBlank() ? null : Rut.normalizar(rut));
        cita.setPacienteTelefono(solicitud.pacienteTelefono().trim());
        cita.setInicio(inicio);
        cita.setFin(fin);
        // Vincula o crea el paciente para que el tecnologo no lo digite de nuevo.
        cita.setClienteId(clienteDeReserva(opticaId, solicitud).orElse(null));
        citaRepositorio.save(cita);
        return new ReservaCreada(inicio, fin, p.getNombre());
    }

    /**
     * Resuelve el paciente de una reserva publica. Si el RUT ya existe en la
     * optica se reutiliza y solo se completan los campos vacios: nunca se
     * sobrescriben datos que el meson ya habia registrado. Si no existe se crea,
     * marcando el origen para que el admin pueda distinguirlo.
     *
     * Sin RUT valido no se crea paciente: la cita queda con los datos de texto,
     * como antes, para no llenar el maestro de clientes sin identificar.
     */
    private Optional<Long> clienteDeReserva(Long opticaId, SolicitudReservaPublica solicitud) {
        String rut = solicitud.pacienteRut();
        if (rut == null || rut.isBlank() || !Rut.esValido(rut)) {
            return Optional.empty();
        }
        String normalizado = Rut.normalizar(rut);
        Optional<Cliente> existente = clientes.findByOpticaIdAndRut(opticaId, normalizado);
        if (existente.isPresent()) {
            Cliente cliente = existente.get();
            boolean cambio = false;
            if (cliente.getTelefonoWhatsapp() == null || cliente.getTelefonoWhatsapp().isBlank()) {
                cliente.setTelefonoWhatsapp(solicitud.pacienteTelefono().trim());
                cambio = true;
            }
            if (cambio) {
                clientes.save(cliente);
            }
            return Optional.of(cliente.getId());
        }
        Cliente nuevo = new Cliente();
        nuevo.setOpticaId(opticaId);
        nuevo.setRut(normalizado);
        nuevo.setNombreCompleto(solicitud.pacienteNombre().trim());
        nuevo.setTelefonoWhatsapp(solicitud.pacienteTelefono().trim());
        nuevo.setNotas("Creado desde la reserva publica el " + LocalDate.now(ServicioProfesionales.ZONA));
        return Optional.of(clientes.save(nuevo).getId());
    }

    public record ReservaCreada(LocalDateTime inicio, LocalDateTime fin, String profesionalNombre) {}

    private void validarReferencias(Long opticaId, SolicitudCita solicitud) {
        if (solicitud.clienteId() != null && clientes.findByIdAndOpticaId(solicitud.clienteId(), opticaId).isEmpty())
            throw ApiException.noEncontrado("Cliente no encontrado");
        if (solicitud.recetaId() != null && recetas.findByIdAndOpticaId(solicitud.recetaId(), opticaId).isEmpty())
            throw ApiException.noEncontrado("Receta no encontrada");
    }

    private void aplicar(Cita cita, SolicitudCita solicitud, Profesional profesional) {
        cita.setClienteId(solicitud.clienteId());
        cita.setPacienteNombre(solicitud.pacienteNombre().trim());
        cita.setPacienteRut(solicitud.pacienteRut() == null || solicitud.pacienteRut().isBlank()
                ? null : Rut.normalizar(solicitud.pacienteRut()));
        cita.setPacienteTelefono(solicitud.pacienteTelefono());
        cita.setProfesionalId(profesional.getId());
        cita.setProfesionalNombre(profesional.getNombre());
        cita.setBox(solicitud.box());
        cita.setInicio(solicitud.inicio());
        cita.setFin(solicitud.fin());
        cita.setNotas(solicitud.notas());
        cita.setRecetaId(solicitud.recetaId());
    }

    private String vacio(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
