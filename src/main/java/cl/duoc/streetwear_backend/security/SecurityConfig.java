package cl.duoc.streetwear_backend.security;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.Assert;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import cl.duoc.streetwear_backend.repositories.UserRepository;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Value("${CAOS_FRONTEND_ORIGIN:}") String frontendOrigin) throws Exception {
        return http
                // La API usa JWT en el encabezado, sin sesiones ni cookies de autenticación.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(storeCors(frontendOrigin)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/contact").permitAll()
                        .requestMatchers("/api/v1/contact").hasRole("admin")
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/products", "/api/v1/products/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/products").hasRole("admin")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/products/*").hasRole("admin")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/products/*").hasRole("admin")
                        .requestMatchers(HttpMethod.POST, "/api/v1/orders").hasRole("customer")
                        .requestMatchers(HttpMethod.GET, "/api/v1/orders", "/api/v1/orders/*").hasAnyRole("customer", "employee")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/orders/*/status").hasRole("employee")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .build();
    }

    private UrlBasedCorsConfigurationSource storeCors(String frontendOrigin) {
        var config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:5173", "http://127.0.0.1:5173"));
        if (!frontendOrigin.isBlank()) {
            config.addAllowedOrigin(frontendOrigin.trim());
        }
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        config.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));

        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/v1/**", config);
        return source;
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("role");
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }

    private OAuth2TokenValidator<Jwt> accountValidator(UserRepository users) {
        return jwt -> {
            try {
                var user = users.findById(Long.parseLong(jwt.getSubject()));
                if (user.isPresent()
                        && user.get().getRole().getValue().equals(jwt.getClaims().get("role"))) {
                    return OAuth2TokenValidatorResult.success();
                }
            } catch (NumberFormatException exception) {
                // Un identificador inválido no corresponde a una cuenta.
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "La cuenta o su rol ya no son válidos", null));
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecretKey jwtKey(@Value("${CAOS_JWT_SECRET:}") String encodedKey,
            @Value("${RENDER:false}") boolean render) {
        if (encodedKey.isBlank()) {
            Assert.state(!render, "Configura CAOS_JWT_SECRET en el entorno de Render");
            return Jwts.SIG.HS256.key().build();
        }

        byte[] key = Base64.getDecoder().decode(encodedKey.trim());
        Assert.isTrue(key.length == 32, "CAOS_JWT_SECRET debe contener 32 bytes en Base64");
        return Keys.hmacShaKeyFor(key);
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey key, UserRepository users) {
        var parser = Jwts.parser().verifyWith(key)
                .sig().clear().add(Jwts.SIG.HS256).and()
                .clockSkewSeconds(60)
                .build();
        var claimConverter = MappedJwtClaimSetConverter.withDefaults(Map.of());
        var validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(JwtService.ISSUER),
                new JwtClaimValidator<Instant>("exp", Objects::nonNull),
                new JwtClaimValidator<String>("sub", subject -> subject != null && subject.matches("[1-9][0-9]*")),
                accountValidator(users));

        return token -> {
            Jwt jwt;
            try {
                var signed = parser.parseSignedClaims(token);
                var claims = claimConverter.convert(signed.getPayload());
                jwt = Jwt.withTokenValue(token)
                        .headers(headers -> headers.putAll(signed.getHeader()))
                        .claims(values -> values.putAll(claims))
                        .build();
            } catch (JwtException | IllegalArgumentException exception) {
                throw new BadJwtException("El token no es válido", exception);
            }

            var result = validator.validate(jwt);
            if (result.hasErrors()) {
                throw new JwtValidationException("El token no es válido", result.getErrors());
            }
            return jwt;
        };
    }
}
