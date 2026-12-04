package cl.opticas.api.auditoria;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ServicioAuditoriaTest {

    @Test
    void reduceElUserAgentAlNavegadorYSistema() {
        String chromeWindows = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

        assertThat(ServicioAuditoria.agenteDe(chromeWindows)).isEqualTo("Chrome / Windows");
    }

    @Test
    void distingueEdgeDeChromeAunqueElUserAgentContengaChrome() {
        String edge = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0";

        assertThat(ServicioAuditoria.agenteDe(edge)).isEqualTo("Edge / Windows");
    }

    @Test
    void reconoceFirefoxEnLinux() {
        String firefox = "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0";

        assertThat(ServicioAuditoria.agenteDe(firefox)).isEqualTo("Firefox / Linux");
    }

    @Test
    void reconoceSafariEnMac() {
        String safari = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 "
                + "(KHTML, like Gecko) Version/17.1 Safari/605.1.15";

        assertThat(ServicioAuditoria.agenteDe(safari)).isEqualTo("Safari / macOS");
    }

    @Test
    void reconoceChromeEnAndroidAntesQueLinux() {
        String android = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";

        assertThat(ServicioAuditoria.agenteDe(android)).isEqualTo("Chrome / Android");
    }

    @Test
    void devuelveNullCuandoNoHayUserAgent() {
        assertThat(ServicioAuditoria.agenteDe(null)).isNull();
        assertThat(ServicioAuditoria.agenteDe("  ")).isNull();
    }

    @Test
    void usaOtroCuandoNoReconoceElAgente() {
        assertThat(ServicioAuditoria.agenteDe("curl/8.4.0")).isEqualTo("Otro / Otro");
    }
}
