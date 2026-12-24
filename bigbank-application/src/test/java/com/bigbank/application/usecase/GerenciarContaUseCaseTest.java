package com.bigbank.application.usecase;

import com.bigbank.application.dto.TransferirCommand;
import com.bigbank.application.exception.RecursoNaoEncontradoException;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.application.port.TransacaoRepository;
import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.conta.ContaPoupanca;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.Email;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
@DisplayName("GerenciarContaUseCase")
class GerenciarContaUseCaseTest {

    private static final Instant INSTANT = Instant.parse("2026-04-15T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(INSTANT, ZoneOffset.UTC);

    @Mock
    private ContaRepository contaRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private TransacaoRepository transacaoRepository;

    private final TransactionRunner directTransactionRunner = new TransactionRunner() {
        @Override
        public <T> T execute(Supplier<T> action) {
            return action.get();
        }
    };

    private GerenciarContaUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new GerenciarContaUseCase(
                contaRepository, clienteRepository, transacaoRepository, directTransactionRunner, CLOCK
        );
    }

    @Test
    @DisplayName("deve abrir conta corrente para cliente ativo usando sequência do repositório")
    void deveAbrirContaCorrenteParaClienteAtivo() {
        UUID clienteId = UUID.randomUUID();
        Cliente ativo = new Cliente(
                clienteId, "Maria", new Cpf("52998224725"), LocalDate.of(1992, 5, 10),
                "Rua 1", "77999887766", new Email("maria@bigbank.com"), "hash", true
        );
        when(clienteRepository.buscarPorId(clienteId)).thenReturn(Optional.of(ativo));
        when(contaRepository.proximoNumeroConta()).thenReturn(1001L);
        when(contaRepository.inserir(any(Conta.class))).thenAnswer(inv -> inv.getArgument(0));

        ContaCorrente aberta = useCase.abrirContaCorrente(clienteId, new BigDecimal("500.00"), new BigDecimal("19.90"));

        assertThat(aberta.getNumeroConta()).isEqualTo(1001L);
        assertThat(aberta.getLimiteChequeEspecial()).isEqualTo(Dinheiro.de("500.00"));
        assertThat(aberta.getCriadaEm()).isEqualTo(INSTANT);

        Cliente inativo = new Cliente(
                clienteId, "Maria", new Cpf("52998224725"), LocalDate.of(1992, 5, 10),
                "Rua 1", "77999887766", new Email("maria@bigbank.com"), "hash", false
        );
        when(clienteRepository.buscarPorId(clienteId)).thenReturn(Optional.of(inativo));
        assertThatThrownBy(() -> useCase.abrirContaCorrente(clienteId, BigDecimal.ZERO, BigDecimal.ZERO))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    @DisplayName("deve executar transferência atômica entre contas distintas e rejeitar mesma conta")
    void deveTransferirEntreContasComAtomicidade() {
        UUID clienteId = UUID.randomUUID();
        ContaCorrente origem = new ContaCorrente(
                UUID.randomUUID(), 1001L, clienteId, Dinheiro.de("300.00"),
                Dinheiro.zero(), Dinheiro.zero(), true, INSTANT
        );
        ContaCorrente destino = new ContaCorrente(
                UUID.randomUUID(), 1002L, UUID.randomUUID(), Dinheiro.de("100.00"),
                Dinheiro.zero(), Dinheiro.zero(), true, INSTANT
        );
        when(contaRepository.buscarPorNumero(1001L)).thenReturn(Optional.of(origem));
        when(contaRepository.buscarPorNumero(1002L)).thenReturn(Optional.of(destino));
        when(contaRepository.salvar(any(Conta.class))).thenAnswer(inv -> inv.getArgument(0));

        UUID transferenciaId = useCase.transferir(new TransferirCommand(
                1001L, 1002L, new BigDecimal("125.00"), "Transferência PIX"
        ));

        assertThat(transferenciaId).isNotNull();
        assertThat(origem.getSaldo()).isEqualTo(Dinheiro.de("175.00"));
        assertThat(destino.getSaldo()).isEqualTo(Dinheiro.de("225.00"));
        verify(contaRepository).salvar(origem);
        verify(contaRepository).salvar(destino);

        assertThatThrownBy(() -> useCase.transferir(new TransferirCommand(
                1001L, 1001L, new BigDecimal("10.00"), "Mesma conta"
        ))).isInstanceOf(ValidacaoException.class);
    }

    @Test
    @DisplayName("deve aplicar rendimento na poupança com Clock fixo e rejeitar em conta corrente")
    void deveAplicarRendimentoApenasEmPoupanca() {
        UUID clienteId = UUID.randomUUID();
        ContaPoupanca poupanca = new ContaPoupanca(
                UUID.randomUUID(), 2001L, clienteId, Dinheiro.de("1000.00"),
                com.bigbank.domain.valueobject.TaxaPercentual.dePercentual(new BigDecimal("0.5")),
                15, null, true, INSTANT
        );
        when(contaRepository.buscarPorNumero(2001L)).thenReturn(Optional.of(poupanca));
        when(contaRepository.salvar(any(Conta.class))).thenAnswer(inv -> inv.getArgument(0));

        Dinheiro rendimento = useCase.aplicarRendimento(2001L);
        assertThat(rendimento).isEqualTo(Dinheiro.de("5.00"));
        assertThat(poupanca.getSaldo()).isEqualTo(Dinheiro.de("1005.00"));

        ContaCorrente corrente = ContaCorrente.abrir(1001L, clienteId, Dinheiro.zero(), Dinheiro.zero(), INSTANT);
        when(contaRepository.buscarPorNumero(1001L)).thenReturn(Optional.of(corrente));
        assertThatThrownBy(() -> useCase.aplicarRendimento(1001L))
                .isInstanceOf(RegraNegocioException.class);

        when(contaRepository.buscarPorNumero(9999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> useCase.buscarPorNumero(9999L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
