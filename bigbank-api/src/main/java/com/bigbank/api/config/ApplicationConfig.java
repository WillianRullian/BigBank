package com.bigbank.api.config;

import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.DashboardQueryPort;
import com.bigbank.application.port.GestorRepository;
import com.bigbank.application.port.PasswordHasher;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.application.port.TransacaoRepository;
import com.bigbank.application.usecase.AutenticarUsuarioUseCase;
import com.bigbank.application.usecase.ConsultarDashboardUseCase;
import com.bigbank.application.usecase.GerenciarClienteUseCase;
import com.bigbank.application.usecase.GerenciarContaUseCase;
import com.bigbank.application.usecase.GerenciarProdutoUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ApplicationConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    AutenticarUsuarioUseCase autenticarUsuarioUseCase(
            ClienteRepository clienteRepository,
            GestorRepository gestorRepository,
            PasswordHasher passwordHasher
    ) {
        return new AutenticarUsuarioUseCase(clienteRepository, gestorRepository, passwordHasher);
    }

    @Bean
    GerenciarClienteUseCase gerenciarClienteUseCase(
            ClienteRepository clienteRepository,
            ContaRepository contaRepository,
            ProdutoRepository produtoRepository,
            PasswordHasher passwordHasher,
            TransactionRunner transactionRunner
    ) {
        return new GerenciarClienteUseCase(
                clienteRepository, contaRepository, produtoRepository, passwordHasher, transactionRunner
        );
    }

    @Bean
    GerenciarContaUseCase gerenciarContaUseCase(
            ContaRepository contaRepository,
            ClienteRepository clienteRepository,
            TransacaoRepository transacaoRepository,
            TransactionRunner transactionRunner,
            Clock clock
    ) {
        return new GerenciarContaUseCase(
                contaRepository, clienteRepository, transacaoRepository, transactionRunner, clock
        );
    }

    @Bean
    GerenciarProdutoUseCase gerenciarProdutoUseCase(
            ProdutoRepository produtoRepository,
            ClienteRepository clienteRepository,
            ContaRepository contaRepository,
            TransactionRunner transactionRunner,
            Clock clock
    ) {
        return new GerenciarProdutoUseCase(
                produtoRepository, clienteRepository, contaRepository, transactionRunner, clock
        );
    }

    @Bean
    ConsultarDashboardUseCase consultarDashboardUseCase(
            ClienteRepository clienteRepository,
            ContaRepository contaRepository,
            ProdutoRepository produtoRepository,
            DashboardQueryPort dashboardQueryPort,
            TransactionRunner transactionRunner,
            Clock clock
    ) {
        return new ConsultarDashboardUseCase(
                clienteRepository, contaRepository, produtoRepository, dashboardQueryPort, transactionRunner, clock
        );
    }
}
