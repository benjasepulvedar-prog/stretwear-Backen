package cl.duoc.streetwear_backend.security;

import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.duoc.streetwear_backend.dto.AuthResponse;
import cl.duoc.streetwear_backend.models.RefreshToken;
import cl.duoc.streetwear_backend.models.User;
import cl.duoc.streetwear_backend.repositories.RefreshTokenRepository;

@Service
public class JwtService {

    public static final String ISSUER = "streetwear-backend";
    public static final long EXPIRATION_SECONDS = 3600;
    public static final long REFRESH_EXPIRATION_SECONDS = 7 * 24 * 3600;

    private final JwtEncoder encoder;
    private final JwtDecoder refreshDecoder;
    private final RefreshTokenRepository refreshTokens;

    public JwtService(JwtEncoder encoder, @Qualifier("refreshJwtDecoder") JwtDecoder refreshDecoder,
            RefreshTokenRepository refreshTokens) {
        this.encoder = encoder;
        this.refreshDecoder = refreshDecoder;
        this.refreshTokens = refreshTokens;
    }

    @Transactional
    public AuthResponse createToken(User user) {
        return createTokenPair(user.getId().toString(), user.getRole().getValue());
    }

    @Transactional
    public AuthResponse refreshToken(String refreshToken) {
        Jwt jwt;
        try {
            jwt = refreshDecoder.decode(refreshToken);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido o expirado");
        }
        RefreshToken storedToken = refreshTokens.findByTokenIdForUpdate(jwt.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Refresh token inválido o ya utilizado"));
        if (!storedToken.getUserId().toString().equals(jwt.getSubject())
                || !storedToken.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido o expirado");
        }
        refreshTokens.delete(storedToken);
        return createTokenPair(jwt.getSubject(), jwt.getClaimAsString("role"));
    }

    private AuthResponse createTokenPair(String subject, String role) {
        Instant now = Instant.now();
        String token = encode(subject, role, "access", UUID.randomUUID().toString(), now, EXPIRATION_SECONDS);
        String refreshTokenId = UUID.randomUUID().toString();
        String refreshToken = encode(subject, role, "refresh", refreshTokenId, now, REFRESH_EXPIRATION_SECONDS);
        refreshTokens.deleteByExpiresAtBefore(now);
        refreshTokens.save(new RefreshToken(
                refreshTokenId, Long.valueOf(subject), now.plusSeconds(REFRESH_EXPIRATION_SECONDS)));
        return new AuthResponse(token, "Bearer", EXPIRATION_SECONDS, role,
                refreshToken, REFRESH_EXPIRATION_SECONDS);
    }

    private String encode(String subject, String role, String tokenUse, String tokenId, Instant now, long lifetime) {
        JwtClaimsSet.Builder claimsBuilder = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(subject)
                .claim("role", role)
                .claim("token_use", tokenUse)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(lifetime));
        if (tokenId != null) claimsBuilder.id(tokenId);
        JwtClaimsSet claims = claimsBuilder.build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
