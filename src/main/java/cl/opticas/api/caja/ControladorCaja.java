package cl.opticas.api.caja;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.caja.dto.ResumenCajaDto;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/caja")
public class ControladorCaja {

    private final ServicioCaja servicioCaja;
    private final ContextoOptica contextoOptica;

    public ControladorCaja(ServicioCaja servicioCaja, ContextoOptica contextoOptica) {
        this.servicioCaja = servicioCaja;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping("/resumen")
    public ResumenCajaDto resumen(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        // El vendedor rinde su turno: ve la caja del dia en curso y no puede
        // consultar periodos anteriores ni el mes completo.
        if (contextoOptica.actual().esVendedor()) {
            LocalDate hoy = LocalDate.now();
            return servicioCaja.resumen(contextoOptica.opticaId(), contextoOptica.sucursalId(),
                    hoy, hoy);
        }
        LocalDate inicio = desde != null ? desde : fecha;
        LocalDate termino = hasta != null ? hasta : inicio;
        return servicioCaja.resumen(contextoOptica.opticaId(), contextoOptica.sucursalId(),
                inicio, termino);
    }
}
