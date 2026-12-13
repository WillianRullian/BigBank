package com.bigbank.application.usecase;

import com.bigbank.application.dto.SimulacaoEmprestimoDto;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.valueobject.Dinheiro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("GerenciarProdutoUseCase")
class GerenciarProdutoUseCaseTest {

    private static final Instant INSTANT = Instant.parse("2026-04-15T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(INSTANT, ZoneOffset.UTC);

    @Mock
    private ProdutoRepository produtoRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private ContaRepository contaRepository;

    private final TransactionRunner directRunner = new TransactionRunner() {
        @Override
        public <T> T execute(Supplier<T> action) {
            return action.get();
        }
    };

    private GerenciarProdutoUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new GerenciarProdutoUseCase(produtoRepository, clienteRepository, contaRepository, directRunner, CLOCK);
    }

    @Test
    @DisplayName("deve pagar fatura de cartão debitando conta do mesmo titular atomicamente")
    void devePagarFaturaDebitandoContaDoTitular() {
        UUID titularId = UUID.randomUUID();
        UUID cartaoId = UUID.randomUUID();
        CartaoCredito cartao = new CartaoCredito(
                cartaoId, titularId, YearMonth.of(2030, 12), Dinheiro.de("2000.00"), Dinheiro.de("600.00"), true
        );
        ContaCorrente contaDoTitular = new ContaCorrente(
                UUID.randomUUID(), 1001L, titularId, Dinheiro.de("1000.00"),
                Dinheiro.zero(), Dinheiro.zero(), true, INSTANT
        );
        ContaCorrente contaDeTerceiro = new ContaCorrente(
                UUID.randomUUID(), 1002L, UUID.randomUUID(), Dinheiro.de("1000.00"),
                Dinheiro.zero(), Dinheiro.zero(), true, INSTANT
        );

        when(produtoRepository.buscarPorId(cartaoId)).thenReturn(Optional.of(cartao));
        when(contaRepository.buscarPorNumero(1002L)).thenReturn(Optional.of(contaDeTerceiro));

        assertThatThrownBy(() -> useCase.pagarFaturaCartao(cartaoId, 1002L, new BigDecimal("200.00")))
                .isInstanceOf(RegraNegocioException.class);

        when(contaRepository.buscarPorNumero(1001L)).thenReturn(Optional.of(contaDoTitular));
        when(contaRepository.salvar(any())).thenAnswer(inv -> inv.getArgument(0));
        when(produtoRepository.salvar(any())).thenAnswer(inv -> inv.getArgument(0));

        CartaoCredito atualizado = useCase.pagarFaturaCartao(cartaoId, 1001L, new BigDecimal("200.00"));

        assertThat(atualizado.getFaturaAtual()).isEqualTo(Dinheiro.de("400.00"));
        assertThat(contaDoTitular.getSaldo()).isEqualTo(Dinheiro.de("800.00"));
        verify(contaRepository).salvar(contaDoTitular);
        verify(produtoRepository).salvar(cartao);
    }

    @Test
    @DisplayName("deve simular empréstimo pela Tabela Price sem persistir")
    void deveSimularEmprestimoSemPersistir() {
        SimulacaoEmprestimoDto dto = useCase.simularEmprestimo(
                new BigDecimal("1000.00"), new BigDecimal("5"), 12
        );

        assertThat(dto.valorParcela()).isEqualByComparingTo("112.83");
        assertThat(dto.valorTotal()).isEqualByComparingTo("1353.96");
        assertThat(dto.totalJuros()).isEqualByComparingTo("353.96");
    }
}
