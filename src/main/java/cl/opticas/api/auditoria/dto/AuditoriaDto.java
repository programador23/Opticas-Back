package cl.opticas.api.auditoria.dto;

import cl.opticas.api.auditoria.AuditoriaAcceso;

import java.time.LocalDateTime;

/** Fila del registro de auditoria para la pantalla de consulta. */
public record AuditoriaDto(
        Long id,
        Long opticaId,
        String opticaNombre,
        Long usuarioId,
        String usuarioEmail,
        String usuarioRol,
        String recurso,
        Long recursoId,
        String accion,
        String resultado,
        String ip,
        String agente,
        LocalDateTime ocurridoEn
) {
    public static AuditoriaDto de(AuditoriaAcceso fila) {
        return new AuditoriaDto(
                fila.getId(),
                fila.getOpticaId(),
                fila.getOpticaNombre(),
                fila.getUsuarioId(),
                fila.getUsuarioEmail(),
                fila.getUsuarioRol(),
                fila.getRecurso(),
                fila.getRecursoId(),
                fila.getAccion(),
                fila.getResultado(),
                fila.getIp(),
                fila.getAgente(),
                fila.getOcurridoEn()
        );
    }
}
