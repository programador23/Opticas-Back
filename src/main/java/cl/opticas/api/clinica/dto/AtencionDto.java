package cl.opticas.api.clinica.dto;

import cl.opticas.api.clinica.AtencionClinica;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Atencion clinica para pantalla e impresion. */
public record AtencionDto(
        Long id,
        Long clienteId,
        String clienteNombre,
        String clienteRut,
        Long profesionalId,
        String profesionalNombre,
        Long citaId,
        LocalDateTime fechaHora,
        String motivoConsulta,
        String antecedentes,
        boolean usaLentes,
        boolean cirugiaRefractiva,
        boolean diabetes,
        BigDecimal avLejosOdSc,
        BigDecimal avLejosOiSc,
        BigDecimal avLejosOdCc,
        BigDecimal avLejosOiCc,
        BigDecimal avCercaOdSc,
        BigDecimal avCercaOiSc,
        BigDecimal avCercaOdCc,
        BigDecimal avCercaOiCc,
        BigDecimal objOdEsfera,
        BigDecimal objOdCilindro,
        Integer objOdEje,
        BigDecimal objOiEsfera,
        BigDecimal objOiCilindro,
        Integer objOiEje,
        BigDecimal pioOd,
        BigDecimal pioOi,
        String diagnosticoCie10,
        String diagnosticoTexto,
        String plan,
        boolean derivado,
        String motivoDerivacion,
        LocalDateTime creadoEn
) {
    public static AtencionDto de(AtencionClinica atencion, String clienteNombre, String clienteRut,
                                 String profesionalNombre) {
        return new AtencionDto(
                atencion.getId(),
                atencion.getClienteId(),
                clienteNombre,
                clienteRut,
                atencion.getProfesionalId(),
                profesionalNombre,
                atencion.getCitaId(),
                atencion.getFechaHora(),
                atencion.getMotivoConsulta(),
                atencion.getAntecedentes(),
                atencion.isUsaLentes(),
                atencion.isCirugiaRefractiva(),
                atencion.isDiabetes(),
                atencion.getAvLejosOdSc(),
                atencion.getAvLejosOiSc(),
                atencion.getAvLejosOdCc(),
                atencion.getAvLejosOiCc(),
                atencion.getAvCercaOdSc(),
                atencion.getAvCercaOiSc(),
                atencion.getAvCercaOdCc(),
                atencion.getAvCercaOiCc(),
                atencion.getObjOdEsfera(),
                atencion.getObjOdCilindro(),
                atencion.getObjOdEje(),
                atencion.getObjOiEsfera(),
                atencion.getObjOiCilindro(),
                atencion.getObjOiEje(),
                atencion.getPioOd(),
                atencion.getPioOi(),
                atencion.getDiagnosticoCie10(),
                atencion.getDiagnosticoTexto(),
                atencion.getPlan(),
                atencion.isDerivado(),
                atencion.getMotivoDerivacion(),
                atencion.getCreadoEn()
        );
    }
}
