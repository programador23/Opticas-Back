package cl.opticas.api.auditoria;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class RecursoAuditadoTest {

    @Test
    void deduceElRecursoYElIdDesdeLaRuta() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/clientes/42");

        RecursoAuditado recurso = RecursoAuditado.deducir(request);

        assertThat(recurso).isNotNull();
        assertThat(recurso.nombre()).isEqualTo("clientes");
        assertThat(recurso.id()).isEqualTo(42L);
        assertThat(recurso.accion()).isEqualTo("LEER");
    }

    @Test
    void deduceElRecursoSinIdCuandoLaRutaNoLoTiene() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/libro-recetas");

        RecursoAuditado recurso = RecursoAuditado.deducir(request);

        assertThat(recurso).isNotNull();
        assertThat(recurso.nombre()).isEqualTo("libro-recetas");
        assertThat(recurso.id()).isNull();
    }

    @Test
    void traduceElMetodoHttpALaAccion() {
        assertThat(accionDe("POST")).isEqualTo("CREAR");
        assertThat(accionDe("PUT")).isEqualTo("MODIFICAR");
        assertThat(accionDe("PATCH")).isEqualTo("MODIFICAR");
        assertThat(accionDe("DELETE")).isEqualTo("ELIMINAR");
        assertThat(accionDe("GET")).isEqualTo("LEER");
    }

    @Test
    void deduceElIdCuandoHayUnSegmentoDeTextoAntes() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/atenciones/cliente/8");

        RecursoAuditado recurso = RecursoAuditado.deducir(request);

        assertThat(recurso).isNotNull();
        assertThat(recurso.nombre()).isEqualTo("atenciones");
        assertThat(recurso.id()).isEqualTo(8L);
    }

    @Test
    void deduceElIdEnRutasConAccionAlFinal() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("PATCH", "/api/libro-recetas/42/anular");

        RecursoAuditado recurso = RecursoAuditado.deducir(request);

        assertThat(recurso).isNotNull();
        assertThat(recurso.id()).isEqualTo(42L);
        assertThat(recurso.accion()).isEqualTo("MODIFICAR");
    }

    @Test
    void deduceElIdEnRutasDeExportacion() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/libro-recetas/exportar");

        RecursoAuditado recurso = RecursoAuditado.deducir(request);

        assertThat(recurso).isNotNull();
        assertThat(recurso.id()).isNull();
    }

    @Test
    void ignoraLasRutasQueNoSonRecursosSensibles() {
        assertThat(RecursoAuditado.deducir(
                new MockHttpServletRequest("GET", "/api/reportes/mensual"))).isNull();
        assertThat(RecursoAuditado.deducir(
                new MockHttpServletRequest("GET", "/actuator/health"))).isNull();
    }

    @Test
    void laAnotacionTienePrioridadSobreLaDeduccion() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/clientes/42");
        Auditado anotacion = anotacionFalsa();

        RecursoAuditado recurso = RecursoAuditado.de(anotacion, request);

        assertThat(recurso.nombre()).isEqualTo("ficha-clinica");
        assertThat(recurso.accion()).isEqualTo("EXPORTAR");
        assertThat(recurso.id()).isEqualTo(42L);
    }

    private String accionDe(String metodo) {
        return RecursoAuditado.deducir(new MockHttpServletRequest(metodo, "/api/clientes/1")).accion();
    }

    private Auditado anotacionFalsa() {
        return new Auditado() {
            @Override
            public String recurso() {
                return "ficha-clinica";
            }

            @Override
            public String accion() {
                return "EXPORTAR";
            }

            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return Auditado.class;
            }
        };
    }
}
