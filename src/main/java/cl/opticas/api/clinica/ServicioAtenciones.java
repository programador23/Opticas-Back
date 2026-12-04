package cl.opticas.api.clinica;

import cl.opticas.api.agenda.Profesional;
import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.clinica.dto.AtencionDto;
import cl.opticas.api.clinica.dto.SolicitudAtencion;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ServicioAtenciones {

    private final AtencionClinicaRepositorio atencionRepositorio;
    private final ClienteRepositorio clienteRepositorio;
    private final ProfesionalRepositorio profesionalRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final FirmaFicha firmaFicha;

    public ServicioAtenciones(AtencionClinicaRepositorio atencionRepositorio,
                              ClienteRepositorio clienteRepositorio,
                              ProfesionalRepositorio profesionalRepositorio,
                              UsuarioRepositorio usuarioRepositorio,
                              FirmaFicha firmaFicha) {
        this.atencionRepositorio = atencionRepositorio;
        this.clienteRepositorio = clienteRepositorio;
        this.profesionalRepositorio = profesionalRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.firmaFicha = firmaFicha;
    }

    /**
     * La ficha clinica la registra quien efectua la prestacion (Decreto 41/2012).
     * Si la optica tiene un tecnologo activo, el admin no puede crearlas: solo
     * puede hacerlo el profesional. El admin queda habilitado unicamente en las
     * opticas sin tecnologo, para no bloquear la operacion.
     */
    @Transactional(readOnly = true)
    public boolean puedeCrearFicha(Long opticaId, boolean esTecnologo) {
        if (esTecnologo) {
            return true;
        }
        return usuarioRepositorio.countByOpticaIdAndRolAndActivoTrue(opticaId, "TECNOLOGO") == 0;
    }

    @Transactional
    public AtencionDto registrar(Long opticaId, Long profesionalId, Long usuarioId,
                                 boolean esTecnologo, SolicitudAtencion solicitud) {
        Cliente cliente = clienteRepositorio
                .findByIdAndOpticaId(solicitud.clienteId(), opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado en esta optica"));

        Profesional profesional = profesionalRepositorio
                .findByIdAndOpticaId(profesionalId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Profesional no encontrado"));

        if (!puedeCrearFicha(opticaId, esTecnologo)) {
            throw ApiException.prohibido(
                    "La ficha clinica la registra el tecnologo de la optica");
        }
        if (solicitud.derivado()
                && (solicitud.motivoDerivacion() == null || solicitud.motivoDerivacion().isBlank())) {
            throw ApiException.solicitudInvalida(
                    "Debe indicar el motivo de la derivacion al oftalmologo");
        }
        if (solicitud.citaId() != null && atencionRepositorio.existsByCitaId(solicitud.citaId())) {
            throw ApiException.conflicto("Esta cita ya tiene una atencion registrada");
        }
        AtencionClinica atencion = new AtencionClinica();
        atencion.setOpticaId(opticaId);
        atencion.setClienteId(cliente.getId());
        atencion.setProfesionalId(profesional.getId());
        atencion.setCitaId(solicitud.citaId());
        atencion.setFechaHora(solicitud.fechaHora() == null
                ? LocalDateTime.now() : solicitud.fechaHora());
        atencion.setMotivoConsulta(solicitud.motivoConsulta());
        atencion.setAntecedentes(solicitud.antecedentes());
        atencion.setUsaLentes(solicitud.usaLentes());
        atencion.setCirugiaRefractiva(solicitud.cirugiaRefractiva());
        atencion.setDiabetes(solicitud.diabetes());
        atencion.setAvLejosOdSc(solicitud.avLejosOdSc());
        atencion.setAvLejosOiSc(solicitud.avLejosOiSc());
        atencion.setAvLejosOdCc(solicitud.avLejosOdCc());
        atencion.setAvLejosOiCc(solicitud.avLejosOiCc());
        atencion.setAvCercaOdSc(solicitud.avCercaOdSc());
        atencion.setAvCercaOiSc(solicitud.avCercaOiSc());
        atencion.setAvCercaOdCc(solicitud.avCercaOdCc());
        atencion.setAvCercaOiCc(solicitud.avCercaOiCc());
        atencion.setObjOdEsfera(solicitud.objOdEsfera());
        atencion.setObjOdCilindro(solicitud.objOdCilindro());
        atencion.setObjOdEje(solicitud.objOdEje());
        atencion.setObjOiEsfera(solicitud.objOiEsfera());
        atencion.setObjOiCilindro(solicitud.objOiCilindro());
        atencion.setObjOiEje(solicitud.objOiEje());
        atencion.setPioOd(solicitud.pioOd());
        atencion.setPioOi(solicitud.pioOi());
        atencion.setDiagnosticoCie10(solicitud.diagnosticoCie10());
        atencion.setDiagnosticoTexto(solicitud.diagnosticoTexto());
        atencion.setPlan(solicitud.plan());
        atencion.setDerivado(solicitud.derivado());
        atencion.setMotivoDerivacion(solicitud.motivoDerivacion());
        atencion.setCreadoPor(usuarioId);

        // Firma electronica simple: hash del contenido + sello de tiempo.
        atencion.setHashSha256(firmaFicha.calcular(atencion));
        atencion.setFirmadoEn(LocalDateTime.now());
        atencion.setFirmadoPor(usuarioId);

        return mapear(atencionRepositorio.save(atencion), cliente, profesional);
    }

    @Transactional(readOnly = true)
    public AtencionDto obtener(Long id, Long opticaId) {
        AtencionClinica atencion = atencionRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Atencion no encontrada"));
        return mapear(atencion, clienteDe(atencion, opticaId), profesionalDe(atencion, opticaId));
    }

    /** Historial clinico del paciente, mas reciente primero. */
    @Transactional(readOnly = true)
    public List<AtencionDto> historialCliente(Long clienteId, Long opticaId) {
        Cliente cliente = clienteRepositorio.findByIdAndOpticaId(clienteId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado en esta optica"));
        return atencionRepositorio
                .findByClienteIdAndOpticaIdOrderByFechaHoraDesc(clienteId, opticaId)
                .stream()
                .map(atencion -> mapear(atencion, cliente, profesionalDe(atencion, opticaId)))
                .toList();
    }

    /** Atenciones del profesional, para su propia agenda. */
    @Transactional(readOnly = true)
    public List<AtencionDto> historialProfesional(Long profesionalId, Long opticaId) {
        return historialProfesional(profesionalId, opticaId, null);
    }

    /**
     * Atenciones del profesional filtradas por nombre o RUT del paciente.
     * El texto vacio devuelve todo el historial.
     */
    @Transactional(readOnly = true)
    public List<AtencionDto> historialProfesional(Long profesionalId, Long opticaId, String texto) {
        Profesional profesional = profesionalRepositorio
                .findByIdAndOpticaId(profesionalId, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Profesional no encontrado"));

        String limpio = texto == null || texto.isBlank() ? null : texto.trim();
        String patron = limpio == null ? null : "%" + limpio.toLowerCase() + "%";

        return atencionRepositorio
                .buscarDelProfesional(opticaId, profesionalId, limpio, patron)
                .stream()
                .map(atencion -> mapear(atencion, clienteDe(atencion, opticaId), profesional))
                .toList();
    }

    private Cliente clienteDe(AtencionClinica atencion, Long opticaId) {
        return clienteRepositorio.findByIdAndOpticaId(atencion.getClienteId(), opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado"));
    }

    private Profesional profesionalDe(AtencionClinica atencion, Long opticaId) {
        return profesionalRepositorio.findByIdAndOpticaId(atencion.getProfesionalId(), opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Profesional no encontrado"));
    }

    private AtencionDto mapear(AtencionClinica atencion, Cliente cliente, Profesional profesional) {
        return AtencionDto.de(atencion, cliente.getNombreCompleto(), cliente.getRut(),
                profesional.getNombre(), firmaFicha.verificar(atencion));
    }
}
