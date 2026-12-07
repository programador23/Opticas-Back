package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServicioFoliosTest {

    private final FolioCafRepositorio repositorio = mock(FolioCafRepositorio.class);
    private final ServicioFolios servicio = new ServicioFolios(repositorio);

    private FolioCaf rango(long desde, long hasta, long actual) {
        FolioCaf folio = new FolioCaf();
        folio.setOpticaId(10L);
        folio.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        folio.setFolioDesde(desde);
        folio.setFolioHasta(hasta);
        folio.setFolioActual(actual);
        folio.setActivo(true);
        return folio;
    }

    @Test
    @DisplayName("Reserva el folio actual y avanza el puntero")
    void reservaElSiguiente() {
        FolioCaf folio = rango(1, 500, 1);
        when(repositorio.bloqueadosDisponibles(10L, 39)).thenReturn(List.of(folio));
        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));

        long reservado = servicio.reservarSiguiente(10L, 39);

        assertThat(reservado).isEqualTo(1);
        assertThat(folio.getFolioActual()).isEqualTo(2);
        assertThat(folio.isActivo()).isTrue();
    }

    @Test
    @DisplayName("Al usar el ultimo folio el rango se desactiva")
    void agotaElRango() {
        FolioCaf folio = rango(1, 5, 5);
        when(repositorio.bloqueadosDisponibles(10L, 39)).thenReturn(List.of(folio));
        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));

        long reservado = servicio.reservarSiguiente(10L, 39);

        assertThat(reservado).isEqualTo(5);
        assertThat(folio.isActivo()).isFalse();
    }

    @Test
    @DisplayName("Sin folios disponibles se rechaza la emision")
    void sinFolios() {
        when(repositorio.bloqueadosDisponibles(10L, 39)).thenReturn(List.of());

        assertThatThrownBy(() -> servicio.reservarSiguiente(10L, 39))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("No quedan folios");
    }

    @Test
    @DisplayName("Avisa cuando quedan pocos folios")
    void avisaPocosFolios() {
        when(repositorio.findByOpticaIdAndTipoDteAndActivoTrueOrderByFolioDesdeAsc(10L, 39))
                .thenReturn(List.of(rango(1, 500, 480)));

        assertThat(servicio.quedanPocos(10L, 39)).isTrue();
        assertThat(servicio.disponibles(10L, 39)).isEqualTo(21);
    }

    @Test
    @DisplayName("Un rango invertido se rechaza al registrar")
    void rangoInvalido() {
        assertThatThrownBy(() -> servicio.registrar(10L, 39, 500, 1, new byte[]{1}, "PRODUCCION"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("rango de folios es invalido");
    }

    @Test
    @DisplayName("Registrar un CAF deja el puntero en el primer folio")
    void registraCaf() {
        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FolioCaf folio = servicio.registrar(10L, 39, 100, 200, new byte[]{1}, "PRODUCCION");

        assertThat(folio.getFolioActual()).isEqualTo(100);
        assertThat(folio.disponibles()).isEqualTo(101);
        assertThat(folio.isActivo()).isTrue();
    }
}
