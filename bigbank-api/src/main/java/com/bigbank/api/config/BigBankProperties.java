package com.bigbank.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "bigbank")
public record BigBankProperties(
        Security security,
        Bootstrap bootstrap,
        Cors cors,
        Seed seed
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

    public record Seed(
            boolean enabled,
            Admin admin,
            ClienteDemo cliente
    ) {
        public record Admin(
                String matricula,
                String nome,
                String login,
                String senha
        ) {
        }

        public record ClienteDemo(
                String nome,
                String cpf,
                String dataNascimento,
                String endereco,
                String telefone,
                String email,
                String senha
        ) {
        }
    }
}
