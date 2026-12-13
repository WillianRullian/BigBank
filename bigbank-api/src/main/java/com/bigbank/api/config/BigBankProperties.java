package com.bigbank.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "bigbank")
public record BigBankProperties(
        Security security,
        Bootstrap bootstrap,
        Cors cors
) {

    public record Security(Jwt jwt) {
        public record Jwt(String secret, long expirationMinutes) {
        }
    }

    public record Bootstrap(GestorSeed gestor) {
        public record GestorSeed(
                boolean enabled,
                String matricula,
                String nome,
                String login,
                String senha
        ) {
        }
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
