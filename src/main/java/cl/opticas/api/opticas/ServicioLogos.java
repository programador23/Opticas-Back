package cl.opticas.api.opticas;

import cl.opticas.api.comun.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Carga y entrega del logo de una optica. La imagen se guarda en la misma
 * base para no depender de un servicio externo ni del disco efimero de
 * Cloud Run.
 */
@Service
public class ServicioLogos {

    /** Limite de tamano del logo: suficiente para un logo nitido y acotado. */
    static final long TAMANO_MAXIMO = 512 * 1024;

    private final OpticaRepositorio opticaRepositorio;

    public ServicioLogos(OpticaRepositorio opticaRepositorio) {
        this.opticaRepositorio = opticaRepositorio;
    }

    /**
     * Valida el archivo sin tocar la base. Se usa en el registro publico para
     * rechazar un logo invalido antes de crear la optica: si se validara
     * despues, la optica quedaria creada y el usuario veria un error.
     */
    public void validar(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw ApiException.solicitudInvalida("Debe adjuntar una imagen");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw ApiException.solicitudInvalida("El logo no puede superar los 512 KB");
        }
        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException ex) {
            throw ApiException.solicitudInvalida("No fue posible leer la imagen");
        }
        if (tipoReal(contenido) == null) {
            throw ApiException.solicitudInvalida("El archivo debe ser una imagen PNG, JPG o SVG");
        }
    }

    @Transactional
    public void guardar(Long opticaId, MultipartFile archivo) {
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        if (archivo == null || archivo.isEmpty()) {
            throw ApiException.solicitudInvalida("Debe adjuntar una imagen");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw ApiException.solicitudInvalida("El logo no puede superar los 512 KB");
        }

        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException ex) {
            throw ApiException.solicitudInvalida("No fue posible leer la imagen");
        }

        // El tipo declarado por el navegador no es confiable: se valida por
        // los bytes iniciales del archivo.
        String tipo = tipoReal(contenido);
        if (tipo == null) {
            throw ApiException.solicitudInvalida("El archivo debe ser una imagen PNG, JPG o SVG");
        }

        optica.setLogo(contenido);
        optica.setLogoTipo(tipo);
        optica.setLogoHash(hash(contenido));
        opticaRepositorio.save(optica);
    }

    @Transactional
    public void eliminar(Long opticaId) {
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        optica.setLogo(null);
        optica.setLogoTipo(null);
        optica.setLogoHash(null);
        opticaRepositorio.save(optica);
    }

    @Transactional(readOnly = true)
    public Logo logo(Long opticaId) {
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        if (!optica.tieneLogo()) {
            throw ApiException.noEncontrado("La optica no tiene logo");
        }
        return new Logo(optica.getLogo(), optica.getLogoTipo(), optica.getLogoHash());
    }

    public record Logo(byte[] contenido, String tipo, String hash) {
    }

    /** Detecta el tipo real por los bytes iniciales del archivo. */
    static String tipoReal(byte[] contenido) {
        if (contenido.length >= 8
                && (contenido[0] & 0xFF) == 0x89 && contenido[1] == 'P'
                && contenido[2] == 'N' && contenido[3] == 'G') {
            return "image/png";
        }
        if (contenido.length >= 3
                && (contenido[0] & 0xFF) == 0xFF && (contenido[1] & 0xFF) == 0xD8
                && (contenido[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        String inicio = new String(contenido, 0, Math.min(contenido.length, 512), java.nio.charset.StandardCharsets.UTF_8)
                .trim().toLowerCase(Locale.ROOT);
        if (inicio.startsWith("<svg") || (inicio.startsWith("<?xml") && inicio.contains("<svg"))) {
            return "image/svg+xml";
        }
        return null;
    }

    static String hash(byte[] contenido) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}
