package cl.opticas.api.agenda;

import cl.opticas.api.agenda.dto.CitaDto;
import cl.opticas.api.agenda.dto.SolicitudCita;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoCita;
import cl.opticas.api.comun.Rut;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class ServicioAgenda {

    private final CitaRepositorio citaRepositorio;

    public ServicioAgenda(CitaRepositorio citaRepositorio) {
        this.citaRepositorio = citaRepositorio;
    }

    @Transactional(readOnly = true)
    public List<CitaDto> delDia(Long opticaId, LocalDate fecha, String profesional) {
        LocalDate dia = fecha == null ? LocalDate.now() : fecha;
        return buscarRango(opticaId, dia, 1, profesional)
                .stream().map(CitaDto::de).toList();
    }

    @Transactional(readOnly = true)
    public List<CitaDto> deSemana(Long opticaId, LocalDate desde, String profesional) {
        LocalDate inicio = desde == null ? LocalDate.now() : desde;
        return buscarRango(opticaId, inicio, 7, profesional)
                .stream().map(CitaDto::de).toList();
    }

    private List<Cita> buscarRango(Long opticaId, LocalDate inicio, int dias, String profesional) {
        String filtro = vacio(profesional);
        return filtro == null
                ? citaRepositorio.delRango(opticaId, inicio.atStartOfDay(),
                        inicio.plusDays(dias).atStartOfDay())
                : citaRepositorio.delRangoPorProfesional(opticaId, inicio.atStartOfDay(),
                        inicio.plusDays(dias).atStartOfDay(), filtro);
    }

    @Transactional
    public CitaDto crear(Long opticaId, SolicitudCita solicitud) {
        if (!solicitud.fin().isAfter(solicitud.inicio())) {
            throw ApiException.solicitudInvalida("La hora de termino debe ser posterior a la de inicio");
        }
        Cita cita = new Cita();
        cita.setOpticaId(opticaId);
        aplicar(cita, solicitud);
        return CitaDto.de(citaRepositorio.save(cita));
    }

    @Transactional
    public CitaDto actualizar(Long id, Long opticaId, SolicitudCita solicitud) {
        if (!solicitud.fin().isAfter(solicitud.inicio())) {
            throw ApiException.solicitudInvalida("La hora de termino debe ser posterior a la de inicio");
        }
        Cita cita = citaRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cita no encontrada"));
        aplicar(cita, solicitud);
        return CitaDto.de(citaRepositorio.save(cita));
    }

    @Transactional
    public CitaDto cambiarEstado(Long id, Long opticaId, EstadoCita estado) {
        if (estado == null) {
            throw ApiException.solicitudInvalida("Debe indicar el estado de la cita");
        }
        Cita cita = citaRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cita no encontrada"));
        cita.setEstado(estado);
        return CitaDto.de(citaRepositorio.save(cita));
    }

    private void aplicar(Cita cita, SolicitudCita solicitud) {
        cita.setClienteId(solicitud.clienteId());
        cita.setPacienteNombre(solicitud.pacienteNombre().trim());
        cita.setPacienteRut(solicitud.pacienteRut() == null || solicitud.pacienteRut().isBlank()
                ? null : Rut.normalizar(solicitud.pacienteRut()));
        cita.setPacienteTelefono(solicitud.pacienteTelefono());
        cita.setProfesionalNombre(solicitud.profesionalNombre().trim());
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
