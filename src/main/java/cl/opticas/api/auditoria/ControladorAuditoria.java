package cl.opticas.api.auditoria;

import cl.opticas.api.auditoria.dto.AuditoriaDto;
import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.comun.Pagina;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Predicate;

/**
 * Consulta del registro de auditoria. Solo el master puede leerlo: el
 * administrador de una optica no debe poder revisar ni borrar el registro de
 * sus propios accesos, porque eso destruye su valor probatorio.
 */
@RestController
@RequestMapping("/api/auditoria")
public class ControladorAuditoria {

    private final AuditoriaRepositorio repositorio;
    private final ContextoOptica contextoOptica;

    public ControladorAuditoria(AuditoriaRepositorio repositorio, ContextoOptica contextoOptica) {
        this.repositorio = repositorio;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public Pagina<AuditoriaDto> listar(
            @RequestParam(required = false) Long opticaId,
            @RequestParam(required = false) String recurso,
            @RequestParam(required = false) Long recursoId,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String resultado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamano) {
        contextoOptica.exigirMaster();

        Specification<AuditoriaAcceso> filtro = (raiz, consulta, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (opticaId != null) {
                condiciones.add(cb.equal(raiz.get("opticaId"), opticaId));
            }
            if (recurso != null && !recurso.isBlank()) {
                condiciones.add(cb.equal(raiz.get("recurso"), recurso));
            }
            if (recursoId != null) {
                condiciones.add(cb.equal(raiz.get("recursoId"), recursoId));
            }
            if (email != null && !email.isBlank()) {
                condiciones.add(cb.equal(raiz.get("usuarioEmail"), email));
            }
            if (resultado != null && !resultado.isBlank()) {
                condiciones.add(cb.equal(raiz.get("resultado"), resultado));
            }
            if (desde != null) {
                condiciones.add(cb.greaterThanOrEqualTo(raiz.get("ocurridoEn"), desde.atStartOfDay()));
            }
            if (hasta != null) {
                condiciones.add(cb.lessThan(raiz.get("ocurridoEn"), hasta.plusDays(1).atStartOfDay()));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };

        var pageable = PageRequest.of(pagina, tamano, Sort.by(Sort.Direction.DESC, "ocurridoEn"));
        return Pagina.de(repositorio.findAll(filtro, pageable).map(AuditoriaDto::de));
    }
}
