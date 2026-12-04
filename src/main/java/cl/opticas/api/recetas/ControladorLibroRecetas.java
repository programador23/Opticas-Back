package cl.opticas.api.recetas;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.comun.Pagina;
import cl.opticas.api.recetas.dto.FiltroLibroRecetas;
import cl.opticas.api.recetas.dto.RecetaDto;
import cl.opticas.api.recetas.exportacion.ExportadorLibroRecetas;
import jakarta.servlet.http.HttpServletResponse;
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
        contextoOptica.exigirOperador();
        FiltroLibroRecetas filtro = new FiltroLibroRecetas(folio, texto, estado, desde, hasta);
        Pageable pageable = PageRequest.of(pagina, tamano);
        return Pagina.de(servicioRecetas.libro(contextoOptica.opticaId(), filtro, pageable,
                profesionalDelUsuario()));
    }

    @GetMapping("/{id}")
    public RecetaDto obtener(@PathVariable Long id) {
        contextoOptica.exigirOperador();
        return servicioRecetas.obtener(id, contextoOptica.opticaId());
    }

    @PatchMapping("/{id}/anular")
    public RecetaDto anular(@PathVariable Long id, @RequestBody MotivoAnulacion solicitud) {
        contextoOptica.exigirOperador();
        return servicioRecetas.anular(id, contextoOptica.opticaId(),
                contextoOptica.usuarioId(), solicitud.motivo());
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
