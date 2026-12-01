package pe.agromarketperu.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey key;
    private final Duration duracion;

    public JwtService(@Value("${agromarket.jwt.secret}") String secret,
            @Value("${agromarket.jwt.expiration-hours:8}") long horas) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.duracion = Duration.ofHours(horas);
    }

    public String generar(int id, String nombre, String correo, String rol) {
        Date ahora = new Date();
        return Jwts.builder()
                .subject(String.valueOf(id))
                .claim("nombre", nombre)
                .claim("correo", correo)
                .claim("rol", rol)
                .issuedAt(ahora)
                .expiration(new Date(ahora.getTime() + duracion.toMillis()))
                .signWith(key)
                .compact();
    }

    public Optional<AuthUser> validar(String token) {
        try {
            Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return Optional.of(new AuthUser(Integer.parseInt(c.getSubject()), c.get("nombre", String.class),
                    c.get("correo", String.class), "", c.get("rol", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
