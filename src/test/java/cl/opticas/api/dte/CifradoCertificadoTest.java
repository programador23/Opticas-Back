package cl.opticas.api.dte;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CifradoCertificadoTest {

    private static final String CLAVE = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    @DisplayName("Cifra y descifra un certificado sin perder bytes")
    void cifraYDescifra() {
        CifradoCertificado cifrado = new CifradoCertificado(CLAVE);
        byte[] original = "contenido del pfx".getBytes(StandardCharsets.UTF_8);

        byte[] cifradoBytes = cifrado.cifrar(original);

        assertThat(cifradoBytes).isNotEqualTo(original);
        assertThat(cifrado.descifrar(cifradoBytes)).isEqualTo(original);
    }

    @Test
    @DisplayName("Dos cifrados del mismo dato producen resultados distintos")
    void usaIvAleatorio() {
        CifradoCertificado cifrado = new CifradoCertificado(CLAVE);
        byte[] original = "clave del pfx".getBytes(StandardCharsets.UTF_8);

        byte[] primero = cifrado.cifrar(original);
        byte[] segundo = cifrado.cifrar(original);

        assertThat(primero).isNotEqualTo(segundo);
        assertThat(cifrado.descifrar(primero)).isEqualTo(original);
        assertThat(cifrado.descifrar(segundo)).isEqualTo(original);
    }

    @Test
    @DisplayName("Sin clave configurada el cifrado no esta disponible")
    void sinClaveNoEstaConfigurado() {
        CifradoCertificado cifrado = new CifradoCertificado("");

        assertThat(cifrado.configurado()).isFalse();
        assertThatThrownBy(() -> cifrado.cifrar(new byte[]{1, 2, 3}))
                .hasMessageContaining("CERT_ENCRYPTION_KEY");
    }

    @Test
    @DisplayName("Una clave de largo invalido impide arrancar")
    void claveDeLargoInvalido() {
        String corta = Base64.getEncoder().encodeToString("corta".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> new CifradoCertificado(corta))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("16, 24 o 32 bytes");
    }

    @Test
    @DisplayName("Un dato cifrado con otra clave no se puede descifrar")
    void claveDistintaNoDescifra() {
        String otra = Base64.getEncoder()
                .encodeToString("fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.UTF_8));
        byte[] cifradoBytes = new CifradoCertificado(CLAVE)
                .cifrar("secreto".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> new CifradoCertificado(otra).descifrar(cifradoBytes))
                .isInstanceOf(IllegalStateException.class);
    }
}
