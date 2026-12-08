package cl.opticas.api.reportes;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.reportes.dto.ReporteMargenesDto;
import cl.opticas.api.reportes.dto.ReporteMensualDto;
import cl.opticas.api.reportes.exportacion.ExportadorReporteMargenes;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
        return servicioReportes.margenes(contextoOptica.opticaId(), contextoOptica.sucursalId(),
                desde, hasta);
    }

    @GetMapping("/mensual")
    public ReporteMensualDto mensual(@RequestParam(required = false) Integer anio) {
        contextoOptica.exigirAdmin();
        return servicioReportes.mensual(contextoOptica.opticaId(), contextoOptica.sucursalId(), anio);
    }

    @GetMapping("/mensual/exportar")
    public ResponseEntity<byte[]> exportarMensual(@RequestParam(required = false) Integer anio) {
        contextoOptica.exigirAdmin();
        Long opticaId = contextoOptica.opticaId();
        ReporteMensualDto reporte = servicioReportes.mensual(opticaId,
                contextoOptica.sucursalId(), anio);
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> cl.opticas.api.comun.ApiException.noEncontrado("Optica no encontrada"));
        String nombre = "ventas-mensuales-" + reporte.meses().get(0).mes() + "_"
                + reporte.meses().get(reporte.meses().size() - 1).mes() + ".xlsx";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(nombre, StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(exportador.excelMensual(optica, reporte));
    }

    @GetMapping("/ordenes/{id}/costos")
    public ServicioReportes.CostosOrden costos(@PathVariable Long id) {
        contextoOptica.exigirAdmin();
        return servicioReportes.costos(contextoOptica.opticaId(), id);
    }

    @PutMapping("/ordenes/{id}/costos")
    public ServicioReportes.CostosOrden actualizarCostos(@PathVariable Long id,
            @Valid @RequestBody ServicioReportes.SolicitudCostos solicitud) {
        contextoOptica.exigirAdmin();
        return servicioReportes.actualizarCostos(contextoOptica.opticaId(), id, solicitud);
    }

    @GetMapping("/margenes/exportar")
    public ResponseEntity<byte[]> exportarMargenes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        contextoOptica.exigirAdmin();
        Long opticaId = contextoOptica.opticaId();
        ReporteMargenesDto reporte = servicioReportes.margenes(opticaId,
                contextoOptica.sucursalId(), desde, hasta);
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
