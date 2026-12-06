package cl.opticas.api.auth;

import cl.opticas.api.comun.ApiException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Verifica los ID tokens que emite Google Sign-In.
 *
 * <p>La verificacion es local contra las claves publicas de Google: valida la
 * firma, el emisor, la expiracion y que el token haya sido emitido para
 * nuestra aplicacion (audiencia). Sin la comprobacion de audiencia, un token
 * de otra app de Google serviria para entrar aqui.
 */
@Service
public class ServicioGoogle {

    private static final Logger registro = LoggerFactory.getLogger(ServicioGoogle.class);

    private final GoogleIdTokenVerifier verificador;
    private final boolean habilitado;

    public ServicioGoogle(@Value("${app.google.client-id:}") String clientId) {
        this.habilitado = clientId != null && !clientId.isBlank();
        this.verificador = habilitado
                ? new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                        .setAudience(List.of(clientId))
                        .build()
                : null;
    }

    public boolean estaHabilitado() {
        return habilitado;
    }

    /**
     * Devuelve los datos verificados del token o lanza 400 si no es valido.
     * El correo solo se acepta si Google lo marco como verificado.
     */
    public DatosGoogle verificar(String idToken) {
        if (!habilitado) {
            throw ApiException.solicitudInvalida(
                    "El inicio de sesion con Google no esta configurado");
        }
        if (idToken == null || idToken.isBlank()) {
            throw ApiException.solicitudInvalida("Falta el token de Google");
        }
        GoogleIdToken token;
        try {
            token = verificador.verify(idToken);
        } catch (Exception ex) {
            registro.warn("No fue posible verificar el token de Google: {}", ex.getMessage());
            throw ApiException.solicitudInvalida("El token de Google no es valido");
        }
        if (token == null) {
            throw ApiException.solicitudInvalida("El token de Google no es valido o expiro");
        }

        GoogleIdToken.Payload datos = token.getPayload();
        String email = datos.getEmail();
        if (email == null || email.isBlank()) {
            throw ApiException.solicitudInvalida("La cuenta de Google no entrega un correo");
        }
        if (!Boolean.TRUE.equals(datos.getEmailVerified())) {
            throw ApiException.solicitudInvalida("El correo de Google no esta verificado");
        }
        return new DatosGoogle(datos.getSubject(), email, (String) datos.get("name"));
    }

    public record DatosGoogle(String sub, String email, String nombre) {
    }
}
