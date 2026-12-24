package com.bigbank.api.security;

import com.bigbank.api.config.BigBankProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import javax.crypto.SecretKey;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SecurityConfig")
class SecurityConfigTest {

    private static final String DEV_SECRET = "dev-only-secret-change-me-0123456789abcdef";

    @Test
    @DisplayName("deve falhar ao iniciar em produção com segredo JWT padrão de desenvolvimento")
    void deveFalharEmProducaoComSegredoPadrao() {
        SecurityConfig config = new SecurityConfig();
        BigBankProperties props = new BigBankProperties(
                new BigBankProperties.Security(new BigBankProperties.Security.Jwt(DEV_SECRET, 60)),
                null,
                null,
                null
        );
        SecretKey key = config.jwtSecretKey(props);
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> config.jwtDecoder(key, props, env))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BIGBANK_JWT_SECRET");
    }

    @Test
    @DisplayName("deve falhar ao iniciar com perfil default de produção e segredo JWT padrão")
    void deveFalharComDefaultProfileProducaoESegredoPadrao() {
        SecurityConfig config = new SecurityConfig();
        BigBankProperties props = new BigBankProperties(
                new BigBankProperties.Security(new BigBankProperties.Security.Jwt(DEV_SECRET, 60)),
                null,
                null,
                null
        );
        SecretKey key = config.jwtSecretKey(props);
        MockEnvironment env = new MockEnvironment();
        env.setDefaultProfiles("prod");

        assertThatThrownBy(() -> config.jwtDecoder(key, props, env))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BIGBANK_JWT_SECRET");
    }

    @Test
    @DisplayName("deve permitir segredo exclusivo em produção")
    void devePermitirSegredoExclusivoEmProducao() {
        SecurityConfig config = new SecurityConfig();
        BigBankProperties props = new BigBankProperties(
                new BigBankProperties.Security(
                        new BigBankProperties.Security.Jwt("prod-unique-secret-0123456789abcdef-strong", 60)),
                null,
                null,
                null
        );
        SecretKey key = config.jwtSecretKey(props);
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("production");

        assertThat(config.jwtDecoder(key, props, env)).isNotNull();
    }
}
