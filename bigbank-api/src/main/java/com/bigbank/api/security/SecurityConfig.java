package com.bigbank.api.security;

import com.bigbank.api.config.BigBankProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

@Configuration
public class SecurityConfig {

    private static final String DEV_ONLY_JWT_SECRET = "dev-only-secret-change-me-0123456789abcdef";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/produtos/emprestimos/simulacao").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        // Endpoints administrativos exclusivos de GESTOR
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/gestores").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/gestores").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/dashboard/gestor").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/clientes").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/clientes").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/clientes/**").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/contas/corrente", "/api/v1/contas/poupanca").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/contas").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/contas/*/taxa-manutencao", "/api/v1/contas/*/rendimento").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/contas/**").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/produtos").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/produtos/cartoes",
                                "/api/v1/produtos/emprestimos",
                                "/api/v1/produtos/investimentos",
                                "/api/v1/produtos/seguros").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/produtos/cartoes/*/limite").hasRole("GESTOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/produtos/**").hasRole("GESTOR")
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                )
                .build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String perfil = jwt.getClaimAsString("perfil");
            if (perfil == null || perfil.isBlank()) {
                return List.of();
            }
            return List.of(new SimpleGrantedAuthority("ROLE_" + perfil));
        });
        return converter;
    }

    @Bean
    SecretKey jwtSecretKey(BigBankProperties properties) {
        String secret = properties.security().jwt().secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("bigbank.security.jwt.secret deve ter pelo menos 32 bytes para HS256.");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey, BigBankProperties properties, Environment environment) {
        boolean isProducao = Stream.concat(
                        Arrays.stream(environment.getActiveProfiles()),
                        Arrays.stream(environment.getDefaultProfiles())
                )
                .anyMatch(profile -> "prod".equalsIgnoreCase(profile) || "production".equalsIgnoreCase(profile));
        if (isProducao && DEV_ONLY_JWT_SECRET.equals(properties.security().jwt().secret())) {
            throw new IllegalStateException(
                    "BIGBANK_JWT_SECRET deve ser configurado com segredo exclusivo em produção."
            );
        }
        return NimbusJwtDecoder.withSecretKey(jwtSecretKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(BigBankProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> origins = properties.cors() != null && properties.cors().allowedOrigins() != null
                ? properties.cors().allowedOrigins()
                : List.of("http://localhost:5173", "http://localhost:3000");
        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "If-None-Match"));
        configuration.setExposedHeaders(List.of("ETag"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
