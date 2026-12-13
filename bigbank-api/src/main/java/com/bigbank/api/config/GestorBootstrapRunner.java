package com.bigbank.api.config;

import com.bigbank.application.port.GestorRepository;
import com.bigbank.application.usecase.AutenticarUsuarioUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Executa o cadastro inicial opcional de um gestor via variáveis de ambiente quando habilitado.
 */
@Component
@Order(10)
public class GestorBootstrapRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(GestorBootstrapRunner.class);

    private final BigBankProperties properties;
    private final GestorRepository gestorRepository;
    private final AutenticarUsuarioUseCase autenticarUsuarioUseCase;

    public GestorBootstrapRunner(
            BigBankProperties properties,
            GestorRepository gestorRepository,
            AutenticarUsuarioUseCase autenticarUsuarioUseCase
    ) {
        this.properties = properties;
        this.gestorRepository = gestorRepository;
        this.autenticarUsuarioUseCase = autenticarUsuarioUseCase;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (properties.bootstrap() == null || properties.bootstrap().gestor() == null) {
            return;
        }
        BigBankProperties.Bootstrap.GestorSeed seed = properties.bootstrap().gestor();
        if (!seed.enabled() || seed.senha() == null || seed.senha().isBlank()
                || seed.login() == null || seed.login().isBlank()) {
            return;
        }

        String loginNormalizado = seed.login().trim().toLowerCase(Locale.ROOT);
        if (gestorRepository.existePorLogin(loginNormalizado)) {
            return;
        }

        autenticarUsuarioUseCase.cadastrarGestor(
                seed.matricula(),
                seed.nome(),
                loginNormalizado,
                seed.senha()
        );
        LOG.info("Gestor inicial provisionado via bootstrap para login '{}'.", loginNormalizado);
    }
}
