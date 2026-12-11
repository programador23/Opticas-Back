package cl.opticas.api.dte;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.security.KeyStore;
import java.util.Base64;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * SimpleAPI corre sobre .NET y no puede abrir el PKCS#12 moderno que escribe
 * el JDK 17 (PBES2 + AES-256): responde "The specified network password is
 * not correct" aunque la clave sea la correcta. El servicio reencodea el
 * keystore a formato legacy al guardarlo.
 */
class CertificadoLegacyTest {

    private static final String CLAVE_PFX = "demo1234";

    private static final String CLAVE_CIFRADO = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    private Map<Long, CertificadoEmisor> almacen;
    private ServicioCertificados servicio;

    @BeforeEach
    void preparar() {
        almacen = new HashMap<>();
        CertificadoEmisorRepositorio repositorio = mock(CertificadoEmisorRepositorio.class);
        when(repositorio.findById(anyLong()))
                .thenAnswer(inv -> Optional.ofNullable(almacen.get(inv.<Long>getArgument(0))));
        when(repositorio.save(any(CertificadoEmisor.class))).thenAnswer(inv -> {
            CertificadoEmisor c = inv.getArgument(0);
            almacen.put(c.getOpticaId(), c);
            return c;
        });
        servicio = new ServicioCertificados(repositorio, new CifradoCertificado(CLAVE_CIFRADO));
    }

    @Test
    @DisplayName("El certificado guardado queda en formato legacy, legible por .NET")
    void guardaEnFormatoLegacy() throws Exception {
        byte[] moderno = certificadoModerno();

        CertificadoEmisor guardado = servicio.guardar(1L, archivo(moderno), CLAVE_PFX);

        byte[] almacenado = new CifradoCertificado(CLAVE_CIFRADO)
                .descifrar(guardado.getArchivoCifrado());

        // El formato legacy usa 3DES: el archivo cambia de tamano y de bytes.
        assertThat(almacenado).isNotEqualTo(moderno);
        assertThat(aliasConClave(almacenado)).isEqualTo("emisor");
    }

    @Test
    @DisplayName("El certificado conserva la clave privada despues del reencodeo")
    void conservaLaClavePrivada() throws Exception {
        servicio.guardar(1L, archivo(certificadoModerno()), CLAVE_PFX);

        byte[] almacenado = servicio.archivoDescifrado(1L);
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(new ByteArrayInputStream(almacenado), CLAVE_PFX.toCharArray());

        assertThat(ks.isKeyEntry("emisor")).isTrue();
        assertThat(ks.getKey("emisor", CLAVE_PFX.toCharArray())).isNotNull();
        assertThat(servicio.claveDescifrada(1L)).isEqualTo(CLAVE_PFX);
    }

    @Test
    @DisplayName("Un certificado ya legacy se puede volver a guardar sin romperse")
    void reencodeoEsIdempotente() throws Exception {
        servicio.guardar(1L, archivo(certificadoModerno()), CLAVE_PFX);
        byte[] primeraVez = servicio.archivoDescifrado(1L);

        servicio.guardar(1L, archivo(primeraVez), CLAVE_PFX);

        assertThat(aliasConClave(servicio.archivoDescifrado(1L))).isEqualTo("emisor");
    }

    @Test
    @DisplayName("Una clave incorrecta se rechaza al guardar")
    void claveIncorrectaSeRechaza() throws Exception {
        byte[] moderno = certificadoModerno();

        assertThatThrownBy(() -> servicio.guardar(1L, archivo(moderno), "otraClave"))
                .hasMessageContaining("No fue posible abrir el certificado");
    }

    private static MockMultipartFile archivo(byte[] contenido) {
        return new MockMultipartFile("archivo", "cert.pfx", "application/pkcs12", contenido);
    }

    /** Genera un PKCS#12 con el formato moderno por defecto del JDK 17. */
    private static byte[] certificadoModerno() throws Exception {
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("cert-test");
        java.nio.file.Path p12 = dir.resolve("moderno.p12");
        try {
            // keytool escribe PKCS#12 con el formato moderno del JDK en uso.
            String keytool = java.nio.file.Path.of(System.getProperty("java.home"), "bin", "keytool")
                    .toString();
            Process proceso = new ProcessBuilder(keytool,
                    "-genkeypair", "-alias", "emisor",
                    "-keyalg", "RSA", "-keysize", "2048", "-validity", "365",
                    "-dname", "CN=Optica de Prueba, O=Prueba, C=CL",
                    "-keystore", p12.toString(),
                    "-storetype", "PKCS12",
                    "-storepass", CLAVE_PFX, "-keypass", CLAVE_PFX)
                    .redirectErrorStream(true)
                    .start();
            String salida = new String(proceso.getInputStream().readAllBytes());
            if (proceso.waitFor() != 0) {
                throw new IllegalStateException("keytool fallo: " + salida);
            }
            return java.nio.file.Files.readAllBytes(p12);
        } finally {
            java.nio.file.Files.deleteIfExists(p12);
            java.nio.file.Files.deleteIfExists(dir);
        }
    }

    /** Abre el keystore y devuelve el primer alias con clave privada. */
    private static String aliasConClave(byte[] pfx) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(new ByteArrayInputStream(pfx), CLAVE_PFX.toCharArray());
        Enumeration<String> alias = ks.aliases();
        while (alias.hasMoreElements()) {
            String nombre = alias.nextElement();
            if (ks.isKeyEntry(nombre)) {
                return nombre;
            }
        }
        return null;
    }
}
