package cl.opticas.api.dte;

import cl.opticas.api.dte.dto.EstadoTributarioDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServicioTributarioTest {

    private final DatosTributariosRepositorio datosRepositorio =
            mock(DatosTributariosRepositorio.class);
    private final CertificadoEmisorRepositorio certificadoRepositorio =
            mock(CertificadoEmisorRepositorio.class);
    private final FolioCafRepositorio folioRepositorio = mock(FolioCafRepositorio.class);
    private final ServicioCertificados certificados = mock(ServicioCertificados.class);
    private final cl.opticas.api.suscripciones.ServicioSuscripciones suscripciones =
            mock(cl.opticas.api.suscripciones.ServicioSuscripciones.class);
    private final cl.opticas.api.opticas.OpticaRepositorio opticaRepositorio =
            mock(cl.opticas.api.opticas.OpticaRepositorio.class);

    private ServicioTributario servicio(boolean apiConfigurada) {
        return servicio(apiConfigurada, true);
    }

    private ServicioTributario servicio(boolean apiConfigurada, boolean planPagado) {
        ConfiguracionSimpleApi api = new ConfiguracionSimpleApi(
                apiConfigurada ? "clave" : "",
                "https://api.simpleapi.cl", "https://servicios.simpleapi.cl",
                "CERTIFICACION");
        when(suscripciones.tienePlanPagado(anyLong())).thenReturn(planPagado);
        return new ServicioTributario(datosRepositorio, certificadoRepositorio,
                folioRepositorio, certificados, api, suscripciones, opticaRepositorio);
    }

    private DatosTributarios datos() {
        DatosTributarios d = new DatosTributarios();
        d.setOpticaId(10L);
        d.setRazonSocial("Optica Prueba SpA");
        d.setGiroSii("Venta de lentes");
        d.setActeco(477300);
        d.setDireccion("Av. Siempre Viva 123");
        d.setComuna("Santiago");
        d.setBoletasHabilitadas(true);
        d.setBoletasVerificadas(true);
        return d;
    }

    private CertificadoEmisor certificado(LocalDate vence) {
        CertificadoEmisor c = new CertificadoEmisor();
        c.setOpticaId(10L);
        c.setNombreArchivo("certificado.pfx");
        c.setVenceEn(vence);
        return c;
    }

    private FolioCaf folios(long desde, long hasta, long actual) {
        FolioCaf f = new FolioCaf();
        f.setOpticaId(10L);
        f.setTipoDte(39);
        f.setFolioDesde(desde);
        f.setFolioHasta(hasta);
        f.setFolioActual(actual);
        f.setActivo(true);
        return f;
    }

    @Test
    @DisplayName("Sin API key configurada no se puede emitir")
    void sinApiKey() {
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(datos()));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.of(certificado(null)));
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(folios(1, 500, 1)));

        EstadoTributarioDto estado = servicio(false).estado(10L);

        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.motivo()).contains("no esta habilitada");
    }

    @Test
    @DisplayName("La prueba gratuita no habilita la emision de boletas")
    void sinPlanPagado() {
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(datos()));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.of(certificado(null)));
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(folios(1, 500, 1)));

        EstadoTributarioDto estado = servicio(true, false).estado(10L);

        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.planPagado()).isFalse();
        // El mensaje tiene que nombrar el plan: si dijera solo "no configurado"
        // el usuario buscaria el problema en los datos tributarios.
        assertThat(estado.motivo()).contains("plan activo");
    }

    @Test
    @DisplayName("Sin datos tributarios no se puede emitir")
    void sinDatos() {
        when(datosRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.of(certificado(null)));
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(folios(1, 500, 1)));

        EstadoTributarioDto estado = servicio(true).estado(10L);

        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.motivo()).contains("datos tributarios");
    }

    @Test
    @DisplayName("Sin certificado digital no se puede emitir")
    void sinCertificado() {
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(datos()));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(folios(1, 500, 1)));

        EstadoTributarioDto estado = servicio(true).estado(10L);

        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.motivo()).contains("certificado digital");
    }

    @Test
    @DisplayName("Un certificado vencido bloquea la emision")
    void certificadoVencido() {
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(datos()));
        when(certificadoRepositorio.findById(10L))
                .thenReturn(Optional.of(certificado(LocalDate.now().minusDays(1))));
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(folios(1, 500, 1)));

        EstadoTributarioDto estado = servicio(true).estado(10L);

        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.motivo()).contains("vencido");
    }

    @Test
    @DisplayName("Sin folios disponibles no se puede emitir")
    void sinFolios() {
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(datos()));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.of(certificado(null)));
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of());

        EstadoTributarioDto estado = servicio(true).estado(10L);

        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.motivo()).contains("folios");
    }

    @Test
    @DisplayName("Con todo configurado la optica puede emitir")
    void todoListo() {
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(datos()));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.of(certificado(null)));
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(folios(1, 500, 1)));

        EstadoTributarioDto estado = servicio(true).estado(10L);

        assertThat(estado.puedeEmitir()).isTrue();
        assertThat(estado.motivo()).isNull();
        assertThat(estado.folios().disponibles()).isEqualTo(500);
    }

    @Test
    @DisplayName("Sin la prueba de emision la optica no puede emitir")
    void exigePruebaDeEmision() {
        DatosTributarios sinPrueba = datos();
        sinPrueba.setBoletasVerificadas(false);
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(sinPrueba));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.of(certificado(null)));
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(folios(1, 500, 1)));

        EstadoTributarioDto estado = servicio(true).estado(10L);

        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.motivo()).contains("prueba de emision");
    }

    @Test
    @DisplayName("Guardar datos crea la fila cuando no existe")
    void guardaDatosNuevos() {
        when(datosRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(datosRepositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of());

        var solicitud = new cl.opticas.api.dte.dto.SolicitudDatosTributarios(
                "Optica Nueva SpA", "Venta de lentes", 477300, 1,
                "Calle 1", "Providencia", true, true, null);

        servicio(true).guardarDatos(10L, solicitud);

        var capturado = org.mockito.ArgumentCaptor.forClass(DatosTributarios.class);
        org.mockito.Mockito.verify(datosRepositorio).save(capturado.capture());
        assertThat(capturado.getValue().getRazonSocial()).isEqualTo("Optica Nueva SpA");
        assertThat(capturado.getValue().isBoletasCertificadas()).isTrue();
        assertThat(capturado.getValue().isBoletasHabilitadas()).isTrue();
        assertThat(capturado.getValue().getCertificadoEn()).isNotNull();
        // Boleta y comprobante conviven: la boleta respalda la venta pagada
        // completa y el comprobante los abonos parciales. En una cuenta nueva
        // el comprobante parte desactivado hasta que el dueno lo active.
        assertThat(capturado.getValue().isComprobanteHabilitado()).isFalse();
    }

    @Test
    @DisplayName("Activar el comprobante no apaga la boleta electronica")
    void comprobanteYBoletaConviven() {
        DatosTributarios existente = datos();
        existente.setBoletasHabilitadas(true);
        existente.setComprobanteHabilitado(false);
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(existente));
        when(datosRepositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of());

        var solicitud = new cl.opticas.api.dte.dto.SolicitudDatosTributarios(
                "Optica Prueba SpA", "Venta de lentes", 477300, 1,
                "Av. Siempre Viva 123", "Santiago", null, null, true);

        servicio(true).guardarDatos(10L, solicitud);

        var capturado = org.mockito.ArgumentCaptor.forClass(DatosTributarios.class);
        org.mockito.Mockito.verify(datosRepositorio).save(capturado.capture());
        assertThat(capturado.getValue().isComprobanteHabilitado()).isTrue();
        assertThat(capturado.getValue().isBoletasHabilitadas())
                .as("la boleta sigue activa: respalda la venta pagada completa")
                .isTrue();
    }

    @Test
    @DisplayName("Apagar el comprobante funciona aunque los datos del SII esten incompletos")
    void apagaComprobanteSinDatosCompletos() {
        DatosTributarios existente = new DatosTributarios();
        existente.setOpticaId(10L);
        existente.setRazonSocial("Optica Mirada Sur");
        existente.setGiroSii("");
        existente.setActeco(0);
        existente.setDireccion("Calle Freire 456");
        existente.setComuna("Concepcion");
        existente.setComprobanteHabilitado(true);
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(existente));
        when(datosRepositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of());

        EstadoTributarioDto estado = servicio(true).actualizarInterruptores(10L, null, false);

        assertThat(existente.isComprobanteHabilitado()).isFalse();
        assertThat(estado.datos().comprobanteHabilitado()).isFalse();
        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.motivo()).contains("Complete los datos tributarios");
    }

    @Test
    @DisplayName("Cambiar un interruptor no pisa los datos del emisor ya guardados")
    void interruptorNoPisaDatosDelEmisor() {
        DatosTributarios existente = datos();
        existente.setComprobanteHabilitado(true);
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(existente));
        when(datosRepositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of());

        servicio(true).actualizarInterruptores(10L, null, false);

        assertThat(existente.isComprobanteHabilitado()).isFalse();
        assertThat(existente.getRazonSocial()).isEqualTo("Optica Prueba SpA");
        assertThat(existente.getActeco()).isEqualTo(477300);
        assertThat(existente.isBoletasHabilitadas()).isTrue();
    }

    @Test
    @DisplayName("Sin fila tributaria el interruptor crea una con los datos de Mi optica")
    void interruptorCreaFilaDesdeOptica() {
        var guardada = new java.util.concurrent.atomic.AtomicReference<DatosTributarios>();
        when(datosRepositorio.findById(10L)).thenAnswer(inv -> Optional.ofNullable(guardada.get()));
        when(datosRepositorio.save(any())).thenAnswer(inv -> {
            guardada.set(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of());
        cl.opticas.api.opticas.Optica optica = new cl.opticas.api.opticas.Optica();
        optica.setId(10L);
        optica.setNombre("Optica Mirada Sur");
        optica.setRazonSocial("Optica Mirada Sur SpA");
        optica.setDireccion("Calle Freire 456");
        optica.setComuna("Concepcion");
        when(opticaRepositorio.findById(10L)).thenReturn(Optional.of(optica));

        EstadoTributarioDto estado = servicio(true).actualizarInterruptores(10L, null, false);

        assertThat(guardada.get().getRazonSocial()).isEqualTo("Optica Mirada Sur SpA");
        assertThat(guardada.get().getDireccion()).isEqualTo("Calle Freire 456");
        assertThat(guardada.get().isComprobanteHabilitado()).isFalse();
        assertThat(estado.datos().comprobanteHabilitado()).isFalse();
        assertThat(estado.puedeEmitir()).isFalse();
    }

    @Test
    @DisplayName("Sin plan pagado no se pueden activar las boletas electronicas")
    void sinPlanNoActivaBoletas() {
        DatosTributarios existente = datos();
        existente.setBoletasHabilitadas(false);
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(existente));
        when(datosRepositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of());

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> servicio(true, false).actualizarInterruptores(10L, true, null))
                .isInstanceOf(cl.opticas.api.comun.ApiException.class)
                .hasMessageContaining("plan activo");
        assertThat(existente.isBoletasHabilitadas()).isFalse();
    }

    @Test
    @DisplayName("Sin plan pagado el comprobante no fiscal si se puede activar")
    void sinPlanSiActivaComprobante() {
        DatosTributarios existente = datos();
        existente.setBoletasHabilitadas(false);
        existente.setComprobanteHabilitado(false);
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(existente));
        when(datosRepositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(certificadoRepositorio.findById(10L)).thenReturn(Optional.empty());
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of());

        EstadoTributarioDto estado = servicio(true, false).actualizarInterruptores(10L, null, true);

        assertThat(existente.isComprobanteHabilitado()).isTrue();
        assertThat(estado.datos().comprobanteHabilitado()).isTrue();
    }

    @Test
    @DisplayName("Con las boletas desactivadas no se puede emitir")
    void boletasDesactivadasBloquean() {
        DatosTributarios datos = datos();
        datos.setBoletasHabilitadas(false);
        when(datosRepositorio.findById(10L)).thenReturn(Optional.of(datos));
        when(certificadoRepositorio.findById(10L))
                .thenReturn(Optional.of(certificado(LocalDate.now().plusYears(1))));
        when(folioRepositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(folios(1, 500, 1)));

        var estado = servicio(true).estado(10L);

        assertThat(estado.puedeEmitir()).isFalse();
        assertThat(estado.motivo()).contains("desactivadas");
    }
}
