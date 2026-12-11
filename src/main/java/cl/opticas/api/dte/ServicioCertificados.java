package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.Key;
import java.security.KeyStore;
import java.security.Security;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Enumeration;

/**
 * Carga y entrega del certificado digital del emisor.
 *
 * <p>El .pfx y su contrasena se guardan cifrados con AES-GCM. Nunca se
 * devuelven al frontend: la API solo informa el nombre del archivo y la fecha
 * de vencimiento.
 */
@Service
public class ServicioCertificados {

    /** Un .pfx con cadena completa rara vez pasa de 20 KB. */
    static final long TAMANO_MAXIMO = 1024 * 1024;

    /** Fuerza al JDK a escribir PKCS#12 en el formato antiguo (3DES). */
    private static final String PROPIEDAD_LEGACY = "keystore.pkcs12.legacy";

    private final CertificadoEmisorRepositorio repositorio;
    private final CifradoCertificado cifrado;

    public ServicioCertificados(CertificadoEmisorRepositorio repositorio,
                                CifradoCertificado cifrado) {
        this.repositorio = repositorio;
        this.cifrado = cifrado;
    }

    /**
     * Valida el .pfx abriendolo con su clave antes de guardarlo. Si la clave
     * es incorrecta o el archivo no es un PKCS#12, se rechaza aqui y no queda
     * un certificado inservible en la base.
     */
    @Transactional
    public CertificadoEmisor guardar(Long opticaId, MultipartFile archivo, String clavePfx) {
        if (!cifrado.configurado()) {
            throw ApiException.solicitudInvalida(
                    "El cifrado de certificados no esta configurado. Falta CERT_ENCRYPTION_KEY.");
        }
        if (archivo == null || archivo.isEmpty()) {
            throw ApiException.solicitudInvalida("Debe adjuntar el certificado .pfx");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw ApiException.solicitudInvalida("El certificado no puede superar 1 MB");
        }
        if (clavePfx == null || clavePfx.isBlank()) {
            throw ApiException.solicitudInvalida("Debe indicar la contrasena del certificado");
        }

        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException ex) {
            throw ApiException.solicitudInvalida("No fue posible leer el certificado");
        }

        LocalDate vence = vencimiento(contenido, clavePfx);
        if (vence != null && vence.isBefore(LocalDate.now())) {
            throw ApiException.solicitudInvalida(
                    "El certificado esta vencido desde el " + vence);
        }

        // SimpleAPI corre sobre .NET y no puede leer el PKCS#12 moderno que
        // escribe el JDK 17 (PBES2 + AES-256). Con ese formato responde
        // "The specified network password is not correct" aunque la clave sea
        // correcta. Se reencodea a PKCS#12 legacy (3DES) al guardarlo.
        byte[] compatible = aLegacy(contenido, clavePfx);

        CertificadoEmisor certificado = repositorio.findById(opticaId)
                .orElseGet(CertificadoEmisor::new);
        certificado.setOpticaId(opticaId);
        certificado.setArchivoCifrado(cifrado.cifrar(compatible));
        certificado.setNombreArchivo(nombreSeguro(archivo.getOriginalFilename()));
        certificado.setClaveCifrada(cifrado.cifrarTexto(clavePfx));
        certificado.setVenceEn(vence);
        return repositorio.save(certificado);
    }

    @Transactional(readOnly = true)
    public boolean existe(Long opticaId) {
        return repositorio.existsById(opticaId);
    }

    @Transactional(readOnly = true)
    public CertificadoEmisor obtener(Long opticaId) {
        return repositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado(
                        "La optica no tiene certificado digital cargado"));
    }

    /** Uso interno: entrega el .pfx descifrado para firmar el DTE. */
    @Transactional(readOnly = true)
    public byte[] archivoDescifrado(Long opticaId) {
        return cifrado.descifrar(obtener(opticaId).getArchivoCifrado());
    }

    /** Uso interno: entrega la contrasena descifrada del .pfx. */
    @Transactional(readOnly = true)
    public String claveDescifrada(Long opticaId) {
        return cifrado.descifrarTexto(obtener(opticaId).getClaveCifrada());
    }

    @Transactional
    public void eliminar(Long opticaId) {
        if (repositorio.existsById(opticaId)) {
            repositorio.deleteById(opticaId);
        }
    }

    /**
     * Reencodea el PKCS#12 al formato legacy (3DES) que entiende .NET.
     *
     * <p>El JDK 17 escribe PKCS#12 con PBES2/AES-256 por defecto. SimpleAPI,
     * que corre sobre .NET Framework, no soporta ese esquema y falla al abrir
     * el keystore con un error de contrasena. El property
     * {@code keystore.pkcs12.legacy} hace que el JDK use el formato antiguo.
     *
     * <p>Se fija con {@link System#setProperty} y no con
     * {@link Security#setProperty}: el proveedor lee la propiedad del sistema,
     * y solo se respeta si se define antes de la primera carga de un
     * PKCS#12 en la JVM.
     *
     * <p>Si el archivo ya viene en formato legacy, el reencodeo es inocuo.
     */
    private byte[] aLegacy(byte[] pfx, String clave) {
        String previo = System.getProperty(PROPIEDAD_LEGACY);
        System.setProperty(PROPIEDAD_LEGACY, "true");
        try {
            char[] password = clave.toCharArray();
            KeyStore origen = KeyStore.getInstance("PKCS12");
            origen.load(new ByteArrayInputStream(pfx), password);

            KeyStore copia = KeyStore.getInstance("PKCS12");
            copia.load(null, password);
            Enumeration<String> alias = origen.aliases();
            while (alias.hasMoreElements()) {
                String nombre = alias.nextElement();
                if (origen.isKeyEntry(nombre)) {
                    Key llave = origen.getKey(nombre, password);
                    copia.setKeyEntry(nombre, llave, password,
                            origen.getCertificateChain(nombre));
                } else {
                    copia.setCertificateEntry(nombre, origen.getCertificate(nombre));
                }
            }

            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            copia.store(salida, password);
            return salida.toByteArray();
        } catch (Exception ex) {
            throw ApiException.solicitudInvalida(
                    "No fue posible abrir el certificado. Verifique el archivo y la contrasena.");
        } finally {
            if (previo == null) {
                System.clearProperty(PROPIEDAD_LEGACY);
            } else {
                System.setProperty(PROPIEDAD_LEGACY, previo);
            }
        }
    }

    /**
     * Fecha de vencimiento del certificado. Se lee del keystore; si el
     * proveedor no expone la fecha, se devuelve nulo y no se bloquea la carga.
     */
    private LocalDate vencimiento(byte[] pfx, String clave) {
        try (InputStream entrada = new java.io.ByteArrayInputStream(pfx)) {
            KeyStore almacen = KeyStore.getInstance("PKCS12");
            almacen.load(entrada, clave.toCharArray());
            Enumeration<String> alias = almacen.aliases();
            while (alias.hasMoreElements()) {
                String nombre = alias.nextElement();
                java.security.cert.Certificate certificado = almacen.getCertificate(nombre);
                if (certificado instanceof java.security.cert.X509Certificate x509) {
                    return x509.getNotAfter().toInstant()
                            .atZone(ZoneId.systemDefault()).toLocalDate();
                }
            }
            return null;
        } catch (Exception ex) {
            throw ApiException.solicitudInvalida(
                    "No fue posible abrir el certificado. Verifique el archivo y la contrasena.");
        }
    }

    /** Evita guardar rutas del cliente en el nombre del archivo. */
    private String nombreSeguro(String original) {
        if (original == null || original.isBlank()) {
            return "certificado.pfx";
        }
        String limpio = original.replace('\\', '/');
        int barra = limpio.lastIndexOf('/');
        String nombre = barra >= 0 ? limpio.substring(barra + 1) : limpio;
        return nombre.length() > 200 ? nombre.substring(0, 200) : nombre;
    }
}
