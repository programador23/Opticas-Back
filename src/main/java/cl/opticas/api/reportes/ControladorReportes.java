package cl.opticas.api.reportes;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.reportes.dto.ReporteMargenesDto;
import cl.opticas.api.reportes.exportacion.ExportadorReporteMargenes;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/reportes")
public class ControladorReportes {

    private final ServicioReportes servicioReportes;
    private final ExportadorReporteMargenes exportador;
    private final OpticaRepositorio opticaRepositorio;
    private final ContextoOptica contextoOptica;

    public ControladorReportes(ServicioReportes servicioReportes,
                               ExportadorReporteMargenes exportador,
                               OpticaRepositorio opticaRepositorio,
                               ContextoOptica contextoOptica) {
        this.servicioReportes = servicioReportes;
        this.exportador = exportador;
        this.opticaRepositorio = opticaRepositorio;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping("/margenes")
    public ReporteMargenesDto margenes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        contextoOptica.exigirAdmin();
        return servicioReportes.margenes(contextoOptica.opticaId(), desde, hasta);
    }

    @GetMapping("/margenes/exportar")
    public ResponseEntity<byte[]> exportarMargenes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        contextoOptica.exigirAdmin();
        Long opticaId = contextoOptica.opticaId();
        ReporteMargenesDto reporte = servicioReportes.margenes(opticaId, desde, hasta);
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> cl.opticas.api.comun.ApiException.noEncontrado("Optica no encontrada"));

        byte[] contenido = exportador.excel(optica, reporte);
        String nombre = "margenes-" + reporte.desde() + "_" + reporte.hasta() + ".xlsx";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(nombre, StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(contenido);
    }
}
