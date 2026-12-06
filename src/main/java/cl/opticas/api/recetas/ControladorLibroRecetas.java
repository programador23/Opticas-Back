package cl.opticas.api.recetas;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.Pagina;
import cl.opticas.api.recetas.dto.FiltroLibroRecetas;
import cl.opticas.api.recetas.dto.RecetaDto;
import cl.opticas.api.recetas.dto.SolicitudReceta;
import cl.opticas.api.recetas.exportacion.ExportadorLibroRecetas;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/libro-recetas")
public class ControladorLibroRecetas {

    private final ServicioRecetas servicioRecetas;
    private final ExportadorLibroRecetas exportador;
    private final ContextoOptica contextoOptica;

    public ControladorLibroRecetas(ServicioRecetas servicioRecetas,
                                   ExportadorLibroRecetas exportador,
                                   ContextoOptica contextoOptica) {
        this.servicioRecetas = servicioRecetas;
        this.exportador = exportador;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public Pagina<RecetaDto> listar(
            @RequestParam(required = false) Long folio,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        contextoOptica.exigirMostrador();
        FiltroLibroRecetas filtro = new FiltroLibroRecetas(folio, texto, estado, desde, hasta);
        Pageable pageable = PageRequest.of(pagina, tamano);
        return Pagina.de(servicioRecetas.libro(contextoOptica.opticaId(), filtro, pageable,
                profesionalDelUsuario()));
    }

    @GetMapping("/{id}")
    public RecetaDto obtener(@PathVariable Long id) {
        contextoOptica.exigirMostrador();
        return servicioRecetas.obtener(id, contextoOptica.opticaId());
    }

    /**
     * Anular es un acto reservado: el vendedor consulta el libro, pero no
     * deja sin efecto una receta emitida por un profesional.
     */
    @PatchMapping("/{id}/anular")
    public RecetaDto anular(@PathVariable Long id, @RequestBody MotivoAnulacion solicitud) {
        contextoOptica.exigirOperador();
        return servicioRecetas.anular(id, contextoOptica.opticaId(),
                contextoOptica.usuarioId(), solicitud.motivo());
    }

    /**
     * Emite una receta con folio. El tecnologo solo puede emitir a su propio
     * nombre. El admin usa su profesional si lo tiene (optica atendida por una
     * sola persona); si no, indica el profesional en el cuerpo.
     */
    @PostMapping
    public RecetaDto emitir(@Valid @RequestBody SolicitudReceta solicitud) {
        contextoOptica.exigirOperador();
        Long opticaId = contextoOptica.opticaId();
        if (contextoOptica.actual().esTecnologo()) {
            return servicioRecetas.emitir(opticaId, contextoOptica.profesionalId(), solicitud);
        }
        Long propio = contextoOptica.profesionalIdOpcional();
        if (propio != null) {
            return servicioRecetas.emitir(opticaId, propio, solicitud);
        }
        Long profesionalId = solicitud.profesionalId();
        if (profesionalId == null) {
            throw ApiException.solicitudInvalida(
                    "Debe indicar el profesional que emite la receta");
        }
        return servicioRecetas.emitir(opticaId, profesionalId, solicitud);
    }

    /**
     * El tecnologo solo ve las recetas que emitio el. El admin y el master
     * ven el libro completo de la optica.
     */
    private String profesionalDelUsuario() {
        if (!contextoOptica.actual().esTecnologo()) {
            return null;
        }
        return servicioRecetas.nombreProfesional(contextoOptica.opticaId(),
                contextoOptica.profesionalId());
    }

    @GetMapping("/exportar")
    public ResponseEntity<byte[]> exportar(
            @RequestParam(defaultValue = "pdf") String formato,
            @RequestParam(required = false) Long folio,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            HttpServletResponse response) throws IOException {
        contextoOptica.exigirMostrador();
        Long opticaId = contextoOptica.opticaId();
        FiltroLibroRecetas filtro = new FiltroLibroRecetas(folio, texto, estado, desde, hasta);
        var recetas = servicioRecetas.libroCompleto(opticaId, filtro, profesionalDelUsuario());
        var optica = servicioRecetas.optica(opticaId);

        boolean excel = "excel".equalsIgnoreCase(formato) || "xlsx".equalsIgnoreCase(formato);
        byte[] contenido = excel
                ? exportador.excel(optica, recetas)
                : exportador.pdf(optica, recetas);
        String nombre = "libro-recetas-" + LocalDate.now() + (excel ? ".xlsx" : ".pdf");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(excel
                ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                : MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(nombre, StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(contenido);
    }

    public record MotivoAnulacion(String motivo) {
    }
}
