package cl.duoc.streetwear_backend.security;

import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import cl.duoc.streetwear_backend.dto.AuthResponse;
import cl.duoc.streetwear_backend.models.User;
import io.jsonwebtoken.Jwts;

@Service
public class JwtService {

    public static final String ISSUER = "streetwear-backend";
    public static final long EXPIRATION_SECONDS = 3600;

    private final SecretKey jwtKey;

    public JwtService(SecretKey jwtKey) {
        this.jwtKey = jwtKey;
    }

    public AuthResponse createToken(User user) {
        Instant now = Instant.now();
        String role = user.getRole().getValue();
        String token = Jwts.builder()
                .issuer(ISSUER)
                .subject(user.getId().toString())
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(EXPIRATION_SECONDS)))
                .signWith(jwtKey, Jwts.SIG.HS256)
                .compact();
        return new AuthResponse(token, "Bearer", EXPIRATION_SECONDS, role);
    }
}
