package cl.opticas.api.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Component
public class ServicioJwt {

    private final SecretKey clave;
    private final long minutosExpiracion;

    public ServicioJwt(@Value("${app.jwt.secret}") String secreto,
                       @Value("${app.jwt.expiration-minutes}") long minutosExpiracion) {
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
        this.minutosExpiracion = minutosExpiracion;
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
                profesionalId == null ? null : profesionalId.longValue()
        );
    }

    public long getMinutosExpiracion() {
        return minutosExpiracion;
    }
}
