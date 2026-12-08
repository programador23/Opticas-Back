package cl.opticas.api.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Component
public class ServicioJwt {

    private static final Logger registro = LoggerFactory.getLogger(ServicioJwt.class);

    /** Minimo de bytes que exige HS512 para la clave. */
    private static final int MINIMO_BYTES = 64;

    private final SecretKey clave;
    private final long minutosExpiracion;

    public ServicioJwt(@Value("${app.jwt.secret}") String secreto,
                       @Value("${app.jwt.expiration-minutes}") long minutosExpiracion) {
        validarSecreto(secreto);
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
        this.minutosExpiracion = minutosExpiracion;
    }

    /**
     * Falla el arranque si el secreto no sirve. Es preferible a arrancar con
     * una clave debil o conocida: cualquiera podria forjar tokens de master.
     */
    private static void validarSecreto(String secreto) {
        if (secreto == null || secreto.isBlank()) {
            throw new IllegalStateException(
                    "Falta JWT_SECRET. Defina la variable de entorno con al menos "
                            + MINIMO_BYTES + " bytes. Generar con: openssl rand -base64 48");
        }
        int bytes = secreto.getBytes(StandardCharsets.UTF_8).length;
        if (bytes < MINIMO_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET es demasiado corto (" + bytes + " bytes). Se requieren al menos "
                            + MINIMO_BYTES + ". Generar con: openssl rand -base64 48");
        }
        if (secreto.startsWith("cambiar-esta-clave")) {
            registro.warn("JWT_SECRET parece ser el valor de ejemplo. "
                    + "Use una clave propia antes de exponer el servicio.");
        }
    }

    public String generar(UsuarioPrincipal principal) {
        Instant ahora = Instant.now();
        var constructor = Jwts.builder()
                .subject(String.valueOf(principal.getId()))
                .claim("rol", principal.getRol())
                .claim("email", principal.getEmail())
                .claim("nombre", principal.getNombre())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(minutosExpiracion, ChronoUnit.MINUTES)));
        if (principal.getOpticaId() != null) {
            constructor.claim("opticaId", principal.getOpticaId())
                    .claim("opticaNombre", principal.getOpticaNombre())
                    .claim("opticaColor", principal.getOpticaColor());
            if (principal.getOpticaLogoHash() != null) {
                constructor.claim("opticaLogoHash", principal.getOpticaLogoHash());
            }
        }
        if (principal.getProfesionalId() != null) {
            constructor.claim("profesionalId", principal.getProfesionalId());
        }
        if (principal.getSucursalId() != null) {
            constructor.claim("sucursalId", principal.getSucursalId());
        }
        return constructor.signWith(clave).compact();
    }

    public UsuarioPrincipal validar(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(clave)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        Number opticaId = claims.get("opticaId", Number.class);
        Number profesionalId = claims.get("profesionalId", Number.class);
        Number sucursalId = claims.get("sucursalId", Number.class);
        return new UsuarioPrincipal(
                Long.valueOf(claims.getSubject()),
                opticaId == null ? null : opticaId.longValue(),
                claims.get("opticaNombre", String.class),
                claims.get("opticaColor", String.class),
                claims.get("opticaLogoHash", String.class),
                claims.get("nombre", String.class),
                claims.get("email", String.class),
                claims.get("rol", String.class),
                null,
                profesionalId == null ? null : profesionalId.longValue(),
                sucursalId == null ? null : sucursalId.longValue()
        );
    }

    public long getMinutosExpiracion() {
        return minutosExpiracion;
    }
}
