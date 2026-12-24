package com.bigbank.application.usecase;

import com.bigbank.application.dto.AtualizarClienteCommand;
import com.bigbank.application.dto.CadastrarClienteCommand;
import com.bigbank.application.exception.ConflitoNegocioException;
import com.bigbank.application.exception.RecursoNaoEncontradoException;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.PasswordHasher;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.produto.CartaoCredito;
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

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("GerenciarClienteUseCase")
class GerenciarClienteUseCaseTest {

    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private ContaRepository contaRepository;
    @Mock
    private ProdutoRepository produtoRepository;
    @Mock
    private PasswordHasher passwordHasher;

    private final TransactionRunner directTransactionRunner = new TransactionRunner() {
        @Override
        public <T> T execute(Supplier<T> action) {
            return action.get();
        }
    };

    private GerenciarClienteUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new GerenciarClienteUseCase(
                clienteRepository, contaRepository, produtoRepository, passwordHasher, directTransactionRunner
        );
    }

    @Test
    @DisplayName("deve cadastrar cliente com senha hasheada e impedir CPF ou email duplicado")
    void deveCadastrarClienteValidandoUnicidade() {
        CadastrarClienteCommand cmd = new CadastrarClienteCommand(
                "Maria Silva", "529.982.247-25", LocalDate.of(1992, 5, 10),
                "Av. Central, 10", "(77) 99988-7766", "maria@bigbank.com", "SenhaForte1"
        );
        when(clienteRepository.existePorCpf(new Cpf("52998224725"))).thenReturn(false);
        when(clienteRepository.existePorEmail(new Email("maria@bigbank.com"))).thenReturn(false);
        when(passwordHasher.hash("SenhaForte1")).thenReturn("$2a$hash");
        when(clienteRepository.inserir(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

        Cliente salvo = useCase.cadastrar(cmd);
        assertThat(salvo.getSenhaHash()).isEqualTo("$2a$hash");
        assertThat(salvo.getCpf().valor()).isEqualTo("52998224725");

        when(clienteRepository.existePorCpf(new Cpf("52998224725"))).thenReturn(true);
        assertThatThrownBy(() -> useCase.cadastrar(cmd)).isInstanceOf(ConflitoNegocioException.class);

        CadastrarClienteCommand senhaFraca = new CadastrarClienteCommand(
                "Maria Silva", "11144477735", LocalDate.of(1992, 5, 10),
                "Av. Central, 10", "(77) 99988-7766", "outra@bigbank.com", "123"
        );
        assertThatThrownBy(() -> useCase.cadastrar(senhaFraca)).isInstanceOf(ValidacaoException.class);
    }

    @Test
    @DisplayName("deve atualizar dados cadastrais e detectar conflito de email de outro cliente")
    void deveAtualizarClienteValidandoEmail() {
        UUID id = UUID.randomUUID();
        Cliente existente = new Cliente(
                id, "Maria", new Cpf("52998224725"), LocalDate.of(1992, 5, 10),
                "Rua 1", "77999887766", new Email("maria@bigbank.com"), "hash", true
        );
        Cliente outro = new Cliente(
                UUID.randomUUID(), "João", new Cpf("11144477735"), LocalDate.of(1990, 1, 1),
                "Rua 2", "77988776655", new Email("joao@bigbank.com"), "hash", true
        );

        when(clienteRepository.buscarPorId(id)).thenReturn(Optional.of(existente));
        when(clienteRepository.buscarPorEmail(new Email("joao@bigbank.com"))).thenReturn(Optional.of(outro));

        assertThatThrownBy(() -> useCase.atualizar(id, new AtualizarClienteCommand(
                "Maria", "Rua 1", "77999887766", "joao@bigbank.com"
        ))).isInstanceOf(ConflitoNegocioException.class);

        when(clienteRepository.buscarPorEmail(new Email("maria.nova@bigbank.com"))).thenReturn(Optional.empty());
        when(clienteRepository.salvar(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

        Cliente atualizado = useCase.atualizar(id, new AtualizarClienteCommand(
                "Maria Nova", "Rua Nova, 99", "77999887766", "maria.nova@bigbank.com"
        ));
        assertThat(atualizado.getNome()).isEqualTo("Maria Nova");
        assertThat(atualizado.getEmail().valor()).isEqualTo("maria.nova@bigbank.com");
    }

    @Test
    @DisplayName("deve bloquear desativação de cliente com saldo em conta ou fatura em aberto")
    void deveBloquearDesativacaoComPendenciasFinanceiras() {
        UUID id = UUID.randomUUID();
        Cliente cliente = new Cliente(
                id, "Maria", new Cpf("52998224725"), LocalDate.of(1992, 5, 10),
                "Rua 1", "77999887766", new Email("maria@bigbank.com"), "hash", true
        );
        when(clienteRepository.buscarPorId(id)).thenReturn(Optional.of(cliente));

        ContaCorrente contaComSaldo = new ContaCorrente(
                UUID.randomUUID(), 1001L, id, Dinheiro.de("50.00"),
                Dinheiro.zero(), Dinheiro.zero(), true, Instant.now()
        );
        when(contaRepository.listarPorCliente(id)).thenReturn(List.of(contaComSaldo));

        assertThatThrownBy(() -> useCase.desativar(id)).isInstanceOf(ConflitoNegocioException.class);

        when(contaRepository.listarPorCliente(id)).thenReturn(List.of());
        CartaoCredito cartaoComFatura = new CartaoCredito(
                UUID.randomUUID(), id, YearMonth.of(2030, 12), Dinheiro.de("1000.00"), Dinheiro.de("120.00"), true
        );
        when(produtoRepository.listarPorCliente(id)).thenReturn(List.of(cartaoComFatura));

        assertThatThrownBy(() -> useCase.desativar(id)).isInstanceOf(ConflitoNegocioException.class);
    }

    @Test
    @DisplayName("deve desativar cliente sem pendências financeiras e lançar erro se inexistente")
    void deveDesativarClienteLimpo() {
        UUID id = UUID.randomUUID();
        Cliente cliente = new Cliente(
                id, "Maria", new Cpf("52998224725"), LocalDate.of(1992, 5, 10),
                "Rua 1", "77999887766", new Email("maria@bigbank.com"), "hash", true
        );
        when(clienteRepository.buscarPorId(id)).thenReturn(Optional.of(cliente));
        when(contaRepository.listarPorCliente(id)).thenReturn(List.of());
        when(produtoRepository.listarPorCliente(id)).thenReturn(List.of());
        when(clienteRepository.salvar(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

        useCase.desativar(id);

        assertThat(cliente.isAtivo()).isFalse();
        verify(clienteRepository).salvar(cliente);

        UUID desconhecido = UUID.randomUUID();
        when(clienteRepository.buscarPorId(desconhecido)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> useCase.buscarPorId(desconhecido))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
