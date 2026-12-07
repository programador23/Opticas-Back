package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Cifra el certificado digital y su clave con AES-GCM.
 *
 * <p>El .pfx y su contrasena son credenciales del SII: si se filtran, un
 * tercero puede emitir documentos a nombre de la optica. Se guardan cifrados
 * en la base y nunca se devuelven por la API.
 *
 * <p>El formato del dato cifrado es {@code IV (12 bytes) || ciphertext || tag},
 * todo en un solo arreglo. El IV es aleatorio en cada operacion: reutilizarlo
 * con GCM rompe la confidencialidad.
 */
@Component
public class CifradoCertificado {

    private static final String ALGORITMO = "AES/GCM/NoPadding";
    private static final int LARGO_IV = 12;
    private static final int LARGO_TAG_BITS = 128;

    private final SecretKeySpec clave;
    private final SecureRandom aleatorio = new SecureRandom();

    public CifradoCertificado(@Value("${app.dte.clave-cifrado:}") String claveBase64) {
        if (claveBase64 == null || claveBase64.isBlank()) {
            this.clave = null;
            return;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(claveBase64.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "CERT_ENCRYPTION_KEY no es base64 valido. Genere una con: openssl rand -base64 32");
        }
        if (bytes.length != 16 && bytes.length != 24 && bytes.length != 32) {
            throw new IllegalStateException(
                    "CERT_ENCRYPTION_KEY debe tener 16, 24 o 32 bytes (AES-128/192/256)");
        }
        this.clave = new SecretKeySpec(bytes, "AES");
    }

    /** Sin clave configurada no se pueden subir certificados. */
    public boolean configurado() {
        return clave != null;
    }

    public byte[] cifrar(byte[] claro) {
        if (!configurado()) {
            throw ApiException.solicitudInvalida(
                    "El cifrado de certificados no esta configurado. Falta CERT_ENCRYPTION_KEY.");
        }
        try {
            byte[] iv = new byte[LARGO_IV];
            aleatorio.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITMO);
            cipher.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(LARGO_TAG_BITS, iv));
            byte[] cifrado = cipher.doFinal(claro);

            byte[] salida = new byte[LARGO_IV + cifrado.length];
            System.arraycopy(iv, 0, salida, 0, LARGO_IV);
            System.arraycopy(cifrado, 0, salida, LARGO_IV, cifrado.length);
            return salida;
        } catch (Exception ex) {
            throw new IllegalStateException("No fue posible cifrar el certificado", ex);
        }
    }

    public byte[] descifrar(byte[] cifrado) {
        if (!configurado()) {
            throw ApiException.solicitudInvalida(
                    "El cifrado de certificados no esta configurado. Falta CERT_ENCRYPTION_KEY.");
        }
        if (cifrado == null || cifrado.length <= LARGO_IV) {
            throw new IllegalStateException("El certificado almacenado esta corrupto");
        }
        try {
            byte[] iv = new byte[LARGO_IV];
            System.arraycopy(cifrado, 0, iv, 0, LARGO_IV);
            Cipher cipher = Cipher.getInstance(ALGORITMO);
            cipher.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(LARGO_TAG_BITS, iv));
            return cipher.doFinal(cifrado, LARGO_IV, cifrado.length - LARGO_IV);
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "No fue posible descifrar el certificado. Verifique CERT_ENCRYPTION_KEY.", ex);
        }
    }

    public byte[] cifrarTexto(String texto) {
        return cifrar(texto.getBytes(StandardCharsets.UTF_8));
    }

    public String descifrarTexto(byte[] cifrado) {
        return new String(descifrar(cifrado), StandardCharsets.UTF_8);
    }
}
