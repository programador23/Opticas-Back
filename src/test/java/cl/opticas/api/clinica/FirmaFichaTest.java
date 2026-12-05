package cl.opticas.api.clinica;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class FirmaFichaTest {

    private final FirmaFicha firma = new FirmaFicha();

    @Test
    void elMismoContenidoProduceSiempreElMismoHash() {
        AtencionClinica una = atencion();
        AtencionClinica otra = atencion();

        assertThat(firma.calcular(una)).isEqualTo(firma.calcular(otra));
    }

    @Test
    void elHashTieneFormatoSha256() {
        String hash = firma.calcular(atencion());

        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
    }

    @Test
    void cambiarUnSoloCampoCambiaElHash() {
        AtencionClinica original = atencion();
        String hashOriginal = firma.calcular(original);

        original.setPioOd(new BigDecimal("22.0"));

        assertThat(firma.calcular(original)).isNotEqualTo(hashOriginal);
    }

    @Test
    void cambiarElDiagnosticoCambiaElHash() {
        AtencionClinica original = atencion();
        String hashOriginal = firma.calcular(original);

        original.setDiagnosticoCie10("H52.2");

        assertThat(firma.calcular(original)).isNotEqualTo(hashOriginal);
    }

    @Test
    void cambiarUnCheckboxCambiaElHash() {
        AtencionClinica original = atencion();
        String hashOriginal = firma.calcular(original);

        original.setDiabetes(true);

        assertThat(firma.calcular(original)).isNotEqualTo(hashOriginal);
    }

    @Test
    void unaFichaSinFirmarNoEsValida() {
        assertThat(firma.verificar(atencion())).isFalse();
    }

    @Test
    void unaFichaFirmadaSinCambiosEsValida() {
        AtencionClinica atencion = atencion();
        atencion.setHashSha256(firma.calcular(atencion));

        assertThat(firma.verificar(atencion)).isTrue();
    }

    @Test
    void unaFichaAlteradaDejaDeSerValida() {
        AtencionClinica atencion = atencion();
        atencion.setHashSha256(firma.calcular(atencion));
        atencion.setPlan("Plan alterado despues de firmar");

        assertThat(firma.verificar(atencion)).isFalse();
    }

    private AtencionClinica atencion() {
        AtencionClinica atencion = new AtencionClinica();
        atencion.setOpticaId(10L);
        atencion.setClienteId(8L);
        atencion.setProfesionalId(3L);
        atencion.setFechaHora(LocalDateTime.of(2026, 12, 4, 19, 30));
        atencion.setMotivoConsulta("Control anual");
        atencion.setAntecedentes("Usa lentes desde los 20 anos");
        atencion.setUsaLentes(true);
        atencion.setCirugiaRefractiva(false);
        atencion.setDiabetes(false);
        atencion.setAvLejosOdSc(new BigDecimal("0.40"));
        atencion.setAvLejosOiSc(new BigDecimal("0.50"));
        atencion.setAvLejosOdCc(new BigDecimal("1.00"));
        atencion.setAvLejosOiCc(new BigDecimal("1.00"));
        atencion.setObjOdEsfera(new BigDecimal("-2.25"));
        atencion.setObjOdCilindro(new BigDecimal("-0.50"));
        atencion.setObjOdEje(175);
        atencion.setObjOiEsfera(new BigDecimal("-2.00"));
        atencion.setObjOiCilindro(new BigDecimal("-0.75"));
        atencion.setObjOiEje(10);
        atencion.setPioOd(new BigDecimal("14.5"));
        atencion.setPioOi(new BigDecimal("15.0"));
        atencion.setDiagnosticoCie10("H52.1");
        atencion.setDiagnosticoTexto("Miopia con astigmatismo");
        atencion.setPlan("Se prescribe lentes monofocales");
        atencion.setDerivado(false);
        return atencion;
    }
}
