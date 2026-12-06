package cl.opticas.api.opticas;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.dto.MiOpticaDto;
import cl.opticas.api.opticas.dto.SolicitudMiOptica;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Configuracion de la propia optica ("Mi optica").
 *
 * <p>La edita el administrador de la optica y el master. El opticaId sale del
 * token, nunca del cliente: un administrador no puede tocar otra optica.
 */
@RestController
@RequestMapping("/api/mi-optica")
public class ControladorMiOptica {

    private final OpticaRepositorio opticaRepositorio;
    private final ContextoOptica contextoOptica;

    public ControladorMiOptica(OpticaRepositorio opticaRepositorio,
                               ContextoOptica contextoOptica) {
        this.opticaRepositorio = opticaRepositorio;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public MiOpticaDto obtener() {
        contextoOptica.exigirAdmin();
        return mapear(buscar());
    }

    @PutMapping
    public MiOpticaDto actualizar(@Valid @RequestBody SolicitudMiOptica solicitud) {
        contextoOptica.exigirAdmin();
        Optica optica = buscar();

        optica.setNombre(solicitud.nombre().trim());
        optica.setRazonSocial(limpiar(solicitud.razonSocial()));
        optica.setGiro(limpiar(solicitud.giro()));
        optica.setDireccion(solicitud.direccion().trim());
        optica.setComuna(solicitud.comuna().trim());
        optica.setRegion(limpiar(solicitud.region()));
        optica.setTelefono(limpiar(solicitud.telefono()));
        optica.setEmailContacto(limpiar(solicitud.emailContacto()));
        optica.setSitioWeb(limpiar(solicitud.sitioWeb()));
        if (solicitud.colorMarca() != null) {
            optica.setColorMarca(solicitud.colorMarca().toUpperCase());
        }
        optica.setPieDocumento(limpiar(solicitud.pieDocumento()));
        optica.setMensajeReceta(limpiar(solicitud.mensajeReceta()));
        if (solicitud.diasAlertaStock() != null) {
            optica.setDiasAlertaStock(solicitud.diasAlertaStock());
        }
        if (solicitud.horaApertura() != null) {
            optica.setHoraApertura(solicitud.horaApertura());
        }
        if (solicitud.horaCierre() != null) {
            optica.setHoraCierre(solicitud.horaCierre());
        }

        return mapear(opticaRepositorio.save(optica));
    }

    private Optica buscar() {
        return opticaRepositorio.findById(contextoOptica.opticaId())
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
    }

    private static String limpiar(String valor) {
        if (valor == null) return null;
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }

    private static MiOpticaDto mapear(Optica optica) {
        return new MiOpticaDto(
                optica.getId(),
                optica.getNombre(),
                optica.getSlug(),
                optica.getRutEmpresa(),
                optica.getRazonSocial(),
                optica.getGiro(),
                optica.getDireccion(),
                optica.getComuna(),
                optica.getRegion(),
                optica.getTelefono(),
                optica.getEmailContacto(),
                optica.getSitioWeb(),
                optica.getColorMarca(),
                optica.getLogoHash(),
                optica.getPieDocumento(),
                optica.getMensajeReceta(),
                optica.getDiasAlertaStock(),
                optica.getHoraApertura(),
                optica.getHoraCierre(),
                optica.isActiva()
        );
    }
}
