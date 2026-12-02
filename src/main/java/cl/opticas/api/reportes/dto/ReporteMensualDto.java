package cl.opticas.api.reportes.dto;

import java.time.LocalDate;
import java.util.List;

public record ReporteMensualDto(String mesComparacion, String mesAnterior,
                               long ventasMesAnteriorClp, List<MesDto> meses) {
    public record MesDto(String mes, LocalDate desde, LocalDate hasta,
                         long ventasClp, long costosClp, long utilidadClp) {}
}
