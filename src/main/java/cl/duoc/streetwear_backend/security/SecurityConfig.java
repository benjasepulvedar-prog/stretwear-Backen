package cl.duoc.streetwear_backend.security;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.jwt.Jwt;
import cl.duoc.streetwear_backend.repositories.UserRepository;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    @Value("${CAOS_FRONTEND_ORIGIN:}")
    private String frontendOrigin;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // La API usa JWT en el encabezado, sin sesiones ni cookies de autenticación.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(storeCors()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login",
                                "/api/v1/auth/refresh").permitAll()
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

    private UrlBasedCorsConfigurationSource storeCors() {
        var config = new CorsConfiguration();
        var allowedOrigins = new ArrayList<>(List.of("http://localhost:5173", "http://127.0.0.1:5173"));
        if (frontendOrigin != null && !frontendOrigin.isBlank()) {
            allowedOrigins.add(frontendOrigin.trim());
        }
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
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
    public SecretKey jwtKey(@Value("${CAOS_JWT_SECRET}") String encodedKey) {
        byte[] key = Base64.getDecoder().decode(encodedKey.trim());
        if (key.length < 32) {
            throw new IllegalStateException("CAOS_JWT_SECRET debe codificar al menos 32 bytes");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey key) {
        return NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    @Primary
    public JwtDecoder jwtDecoder(SecretKey key, UserRepository users) {
        return buildJwtDecoder(key, users,
                new JwtClaimValidator<String>("token_use", usage -> usage == null || "access".equals(usage)));
    }

    @Bean("refreshJwtDecoder")
    public JwtDecoder refreshJwtDecoder(SecretKey key, UserRepository users) {
        return buildJwtDecoder(key, users, new JwtClaimValidator<String>("token_use", "refresh"::equals));
    }

    private JwtDecoder buildJwtDecoder(SecretKey key, UserRepository users,
            OAuth2TokenValidator<Jwt> tokenUseValidator) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(JwtService.ISSUER),
                new JwtClaimValidator<Instant>("exp", Objects::nonNull),
                new JwtClaimValidator<String>("sub", subject -> subject != null && subject.matches("[1-9][0-9]*")),
                tokenUseValidator,
                accountValidator(users)));
        return decoder;
    }
}
