package com.bigbank.api;

import com.bigbank.api.config.BigBankProperties;
import com.bigbank.api.config.BigBankProperties.Seed;
import com.bigbank.api.config.BigBankProperties.Seed.Admin;
import com.bigbank.api.config.BigBankProperties.Seed.ClienteDemo;
import com.bigbank.api.config.DadosTesteSeedRunner;
import com.bigbank.application.dto.CadastrarClienteCommand;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.GestorRepository;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.application.usecase.AutenticarUsuarioUseCase;
import com.bigbank.application.usecase.GerenciarClienteUseCase;
import com.bigbank.application.usecase.GerenciarContaUseCase;
import com.bigbank.application.usecase.GerenciarProdutoUseCase;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.produto.Seguro;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.Email;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DadosTesteSeedRunner - guardrails de ambiente, validação e idempotência")
class DadosTesteSeedRunnerGuardrailTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-06-01T12:00:00Z"), ZoneOffset.UTC);

    @Mock
    private GestorRepository gestorRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private TransactionRunner transactionRunner;

    @Mock
    private AutenticarUsuarioUseCase autenticarUsuarioUseCase;

    @Mock
    private GerenciarClienteUseCase gerenciarClienteUseCase;

    @Mock
    private GerenciarContaUseCase gerenciarContaUseCase;

    @Mock
    private GerenciarProdutoUseCase gerenciarProdutoUseCase;

    private DadosTesteSeedRunner criarRunner(Seed seed, String... perfisAtivos) {
        MockEnvironment environment = new MockEnvironment();
        if (perfisAtivos.length > 0) {
            environment.setActiveProfiles(perfisAtivos);
        }
        return criarRunnerComAmbiente(seed, environment);
    }

    private DadosTesteSeedRunner criarRunnerComPerfisPadrao(Seed seed, String... perfisPadrao) {
        MockEnvironment environment = new MockEnvironment();
        environment.setDefaultProfiles(perfisPadrao);
        return criarRunnerComAmbiente(seed, environment);
    }

    private DadosTesteSeedRunner criarRunnerComAmbiente(Seed seed, MockEnvironment environment) {
        BigBankProperties properties = new BigBankProperties(null, null, null, seed);
        return new DadosTesteSeedRunner(
                properties,
                environment,
                FIXED_CLOCK,
                gestorRepository,
                clienteRepository,
                contaRepository,
                produtoRepository,
                transactionRunner,
                autenticarUsuarioUseCase,
                gerenciarClienteUseCase,
                gerenciarContaUseCase,
                gerenciarProdutoUseCase
        );
    }

    private void stubTransacaoDireta() {
        when(transactionRunner.execute(any())).thenAnswer(invocation -> {
            Supplier<?> action = invocation.getArgument(0);
            return action.get();
        });
    }

    private static Admin adminValido() {
        return new Admin("MAT-ADMIN-001", "Administrador BigBank", "admin.bigbank", "Admin@BigBank2026");
    }

    private static ClienteDemo clienteValido() {
        return new ClienteDemo(
                "Maria Clara Teste",
                "52998224725",
                "1994-06-15",
                "Av. Paulista, 1000 - São Paulo, SP",
                "(11) 99876-5432",
                "teste@bigbank.dev",
                "Teste@BigBank2026"
        );
    }

    private static Cliente clienteDominio(boolean ativo) {
        return new Cliente(
                UUID.randomUUID(),
                "Maria Clara Teste",
                new Cpf("52998224725"),
                LocalDate.of(1994, 6, 15),
                "Av. Paulista, 1000 - São Paulo, SP",
                "(11) 99876-5432",
                new Email("teste@bigbank.dev"),
                "$2a$10$hashDeTeste",
                ativo
        );
    }

    private static ContaCorrente contaCorrenteExemplo(UUID clienteId) {
        return ContaCorrente.abrir(
                1001L,
                clienteId,
                Dinheiro.de(new BigDecimal("2500.00")),
                Dinheiro.de(new BigDecimal("29.90")),
                FIXED_CLOCK.instant()
        );
    }

    private static Seguro seguroExemplo(UUID clienteId) {
        return Seguro.contratar(
                clienteId,
                "Seguro Vida e Proteção Financeira",
                Dinheiro.de(new BigDecimal("49.90")),
                Dinheiro.de(new BigDecimal("150000.00"))
        );
    }

    private void verificarNenhumaInteracao() {
        verifyNoInteractions(
                gestorRepository,
                clienteRepository,
                contaRepository,
                produtoRepository,
                transactionRunner,
                autenticarUsuarioUseCase,
                gerenciarClienteUseCase,
                gerenciarContaUseCase,
                gerenciarProdutoUseCase
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "PROD", "production", "PRODUCTION", " Prod "})
    @DisplayName("deve lançar IllegalStateException para perfis ativos de produção (case-insensitive)")
    void deveBloquearSeedQuandoPerfilProducaoEstiverAtivo(String perfilProducao) {
        DadosTesteSeedRunner runner = criarRunner(new Seed(true, adminValido(), clienteValido()), perfilProducao);

        assertThatThrownBy(runner::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("prod");

        verificarNenhumaInteracao();
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "PROD", "production", "PRODUCTION"})
    @DisplayName("deve lançar IllegalStateException quando perfil de produção vier via defaultProfiles")
    void deveBloquearSeedQuandoPerfilProducaoEstiverEmDefaultProfiles(String perfilProducao) {
        DadosTesteSeedRunner runner = criarRunnerComPerfisPadrao(
                new Seed(true, adminValido(), clienteValido()),
                perfilProducao
        );

        assertThatThrownBy(runner::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("prod");

        verificarNenhumaInteracao();
    }

    @Test
    @DisplayName("deve bloquear seed quando perfil prod estiver combinado com perfil dev")
    void deveBloquearSeedQuandoPerfilProdCombinadoComDev() {
        DadosTesteSeedRunner runner = criarRunner(new Seed(true, adminValido(), clienteValido()), "dev", "prod");

        assertThatThrownBy(runner::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("prod");

        verificarNenhumaInteracao();
    }

    @Test
    @DisplayName("deve ser no-op quando propriedade seed for nula")
    void deveSerNoOpQuandoSeedForNulo() {
        DadosTesteSeedRunner runner = criarRunner(null, "prod");

        assertThatCode(runner::executarSeed).doesNotThrowAnyException();

        verificarNenhumaInteracao();
    }

    @Test
    @DisplayName("deve ser no-op quando bigbank.seed.enabled for false mesmo com perfil prod ou credenciais vazias")
    void deveSerNoOpQuandoSeedEstiverDesabilitado() {
        DadosTesteSeedRunner runnerProd = criarRunner(new Seed(false, adminValido(), clienteValido()), "prod");
        DadosTesteSeedRunner runnerDev = criarRunner(new Seed(false, null, null), "dev");

        assertThatCode(runnerProd::executarSeed).doesNotThrowAnyException();
        assertThatCode(runnerDev::executarSeed).doesNotThrowAnyException();

        verificarNenhumaInteracao();
    }

    @Test
    @DisplayName("deve falhar rapidamente quando habilitado sem seção bigbank.seed.admin")
    void deveFalharQuandoHabilitadoSemConfiguracaoAdmin() {
        DadosTesteSeedRunner runner = criarRunner(new Seed(true, null, clienteValido()), "dev");

        assertThatThrownBy(runner::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.admin");

        verificarNenhumaInteracao();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("deve falhar rapidamente quando habilitado com login ou senha de admin em branco")
    void deveFalharQuandoCredenciaisAdminEstiveremEmBranco(String valorInvalido) {
        Admin adminSemLogin = new Admin("MAT-ADMIN-001", "Admin", valorInvalido, "Admin@BigBank2026");
        DadosTesteSeedRunner runnerSemLogin = criarRunner(new Seed(true, adminSemLogin, clienteValido()), "dev");

        assertThatThrownBy(runnerSemLogin::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.admin.login");

        Admin adminSemSenha = new Admin("MAT-ADMIN-001", "Admin", "admin.bigbank", valorInvalido);
        DadosTesteSeedRunner runnerSemSenha = criarRunner(new Seed(true, adminSemSenha, clienteValido()), "dev");

        assertThatThrownBy(runnerSemSenha::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.admin.senha");

        verificarNenhumaInteracao();
    }

    @Test
    @DisplayName("deve falhar rapidamente quando habilitado sem seção bigbank.seed.cliente")
    void deveFalharQuandoHabilitadoSemConfiguracaoCliente() {
        DadosTesteSeedRunner runner = criarRunner(new Seed(true, adminValido(), null), "dev");

        assertThatThrownBy(runner::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.cliente");

        verificarNenhumaInteracao();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("deve falhar rapidamente quando habilitado com e-mail ou senha do cliente em branco")
    void deveFalharQuandoCredenciaisClienteEstiveremEmBranco(String valorInvalido) {
        ClienteDemo clienteSemEmail = new ClienteDemo(
                "Maria Clara Teste", "52998224725", "1994-06-15",
                "Av. Paulista, 1000", "(11) 99876-5432", valorInvalido, "Teste@BigBank2026"
        );
        DadosTesteSeedRunner runnerSemEmail = criarRunner(new Seed(true, adminValido(), clienteSemEmail), "dev");

        assertThatThrownBy(runnerSemEmail::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.cliente.email");

        ClienteDemo clienteSemSenha = new ClienteDemo(
                "Maria Clara Teste", "52998224725", "1994-06-15",
                "Av. Paulista, 1000", "(11) 99876-5432", "teste@bigbank.dev", valorInvalido
        );
        DadosTesteSeedRunner runnerSemSenha = criarRunner(new Seed(true, adminValido(), clienteSemSenha), "dev");

        assertThatThrownBy(runnerSemSenha::executarSeed)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.cliente.senha");

        verificarNenhumaInteracao();
    }

    @Test
    @DisplayName("deve falhar rapidamente com IllegalStateException citando propriedade quando CPF, data-nascimento ou e-mail do cliente forem inválidos")
    void deveFalharQuandoCamposFormatadosDoClienteForemInvalidos() {
        ClienteDemo clienteCpfInvalido = new ClienteDemo(
                "Maria Clara Teste", "12345678900", "1994-06-15",
                "Av. Paulista, 1000", "(11) 99876-5432", "teste@bigbank.dev", "Teste@BigBank2026"
        );
        assertThatThrownBy(() -> criarRunner(new Seed(true, adminValido(), clienteCpfInvalido), "dev").executarSeed())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.cliente.cpf");

        ClienteDemo clienteDataInvalida = new ClienteDemo(
                "Maria Clara Teste", "52998224725", "15/06/1994",
                "Av. Paulista, 1000", "(11) 99876-5432", "teste@bigbank.dev", "Teste@BigBank2026"
        );
        assertThatThrownBy(() -> criarRunner(new Seed(true, adminValido(), clienteDataInvalida), "dev").executarSeed())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.cliente.data-nascimento");

        ClienteDemo clienteEmailInvalido = new ClienteDemo(
                "Maria Clara Teste", "52998224725", "1994-06-15",
                "Av. Paulista, 1000", "(11) 99876-5432", "email-sem-arroba", "Teste@BigBank2026"
        );
        assertThatThrownBy(() -> criarRunner(new Seed(true, adminValido(), clienteEmailInvalido), "dev").executarSeed())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bigbank.seed.cliente.email");

        verificarNenhumaInteracao();
    }

    @Test
    @DisplayName("deve preservar espaços à esquerda e à direita nas senhas de admin e cliente sem aplicar trim")
    void devePreservarEspacosNasSenhasSemTrim() {
        String senhaAdminComEspacos = "  Admin@BigBank2026  ";
        String senhaClienteComEspacos = "  Teste@BigBank2026  ";
        Admin admin = new Admin("MAT-ADMIN-001", "Administrador BigBank", "admin.bigbank", senhaAdminComEspacos);
        ClienteDemo clienteDemo = new ClienteDemo(
                "Maria Clara Teste", "52998224725", "1994-06-15",
                "Av. Paulista, 1000 - São Paulo, SP", "(11) 99876-5432", "teste@bigbank.dev", senhaClienteComEspacos
        );
        Cliente clienteCriado = clienteDominio(true);

        stubTransacaoDireta();
        when(gestorRepository.existePorLogin("admin.bigbank")).thenReturn(false);
        when(gestorRepository.existePorMatriculaFuncional("MAT-ADMIN-001")).thenReturn(false);
        when(clienteRepository.buscarPorEmail(new Email("teste@bigbank.dev"))).thenReturn(Optional.empty());
        when(clienteRepository.buscarPorCpf(new Cpf("52998224725"))).thenReturn(Optional.empty());
        when(gerenciarClienteUseCase.cadastrar(any())).thenReturn(clienteCriado);
        when(contaRepository.listarPorCliente(clienteCriado.getId()))
                .thenReturn(List.of(contaCorrenteExemplo(clienteCriado.getId())));

        DadosTesteSeedRunner runner = criarRunner(new Seed(true, admin, clienteDemo), "dev");
        assertThatCode(runner::executarSeed).doesNotThrowAnyException();

        verify(autenticarUsuarioUseCase).cadastrarGestor(
                "MAT-ADMIN-001", "Administrador BigBank", "admin.bigbank", senhaAdminComEspacos
        );
        ArgumentCaptor<CadastrarClienteCommand> captor = ArgumentCaptor.forClass(CadastrarClienteCommand.class);
        verify(gerenciarClienteUseCase).cadastrar(captor.capture());
        assertThat(captor.getValue().senha()).isEqualTo(senhaClienteComEspacos);
    }

    @Test
    @DisplayName("deve ignorar cadastro do gestor admin quando matrícula funcional já existir")
    void deveIgnorarCadastroGestorQuandoMatriculaFuncionalJaExistir() {
        Cliente clienteExistente = clienteDominio(true);

        stubTransacaoDireta();
        when(gestorRepository.existePorLogin("admin.bigbank")).thenReturn(false);
        when(gestorRepository.existePorMatriculaFuncional("MAT-ADMIN-001")).thenReturn(true);
        when(clienteRepository.buscarPorEmail(new Email("teste@bigbank.dev"))).thenReturn(Optional.of(clienteExistente));
        when(contaRepository.listarPorCliente(clienteExistente.getId()))
                .thenReturn(List.of(contaCorrenteExemplo(clienteExistente.getId())));

        DadosTesteSeedRunner runner = criarRunner(new Seed(true, adminValido(), clienteValido()), "dev");
        assertThatCode(runner::executarSeed).doesNotThrowAnyException();

        verify(gestorRepository).existePorLogin("admin.bigbank");
        verify(gestorRepository).existePorMatriculaFuncional("MAT-ADMIN-001");
        verifyNoInteractions(
                autenticarUsuarioUseCase,
                gerenciarClienteUseCase,
                gerenciarContaUseCase,
                gerenciarProdutoUseCase
        );
    }

    @Test
    @DisplayName("deve ignorar criação de contas e produtos quando cliente pré-existente estiver inativo")
    void deveIgnorarCarteiraQuandoClienteExistenteEstiverInativo() {
        Cliente clienteInativo = clienteDominio(false);

        stubTransacaoDireta();
        when(gestorRepository.existePorLogin("admin.bigbank")).thenReturn(true);
        when(clienteRepository.buscarPorEmail(new Email("teste@bigbank.dev"))).thenReturn(Optional.of(clienteInativo));

        DadosTesteSeedRunner runner = criarRunner(new Seed(true, adminValido(), clienteValido()), "dev");
        assertThatCode(runner::executarSeed).doesNotThrowAnyException();

        verifyNoInteractions(
                autenticarUsuarioUseCase,
                gerenciarClienteUseCase,
                contaRepository,
                produtoRepository,
                gerenciarContaUseCase,
                gerenciarProdutoUseCase
        );
    }

    @Test
    @DisplayName("deve ignorar seed de carteira quando cliente pré-existente já possuir contas")
    void deveIgnorarCarteiraQuandoClienteJaPossuirContas() {
        Cliente clienteAtivo = clienteDominio(true);

        stubTransacaoDireta();
        when(gestorRepository.existePorLogin("admin.bigbank")).thenReturn(true);
        when(clienteRepository.buscarPorEmail(new Email("teste@bigbank.dev"))).thenReturn(Optional.of(clienteAtivo));
        when(contaRepository.listarPorCliente(clienteAtivo.getId()))
                .thenReturn(List.of(contaCorrenteExemplo(clienteAtivo.getId())));

        DadosTesteSeedRunner runner = criarRunner(new Seed(true, adminValido(), clienteValido()), "dev");
        assertThatCode(runner::executarSeed).doesNotThrowAnyException();

        verify(contaRepository).listarPorCliente(clienteAtivo.getId());
        verifyNoInteractions(
                autenticarUsuarioUseCase,
                gerenciarClienteUseCase,
                produtoRepository,
                gerenciarContaUseCase,
                gerenciarProdutoUseCase
        );
    }

    @Test
    @DisplayName("deve ignorar seed de carteira quando cliente pré-existente não possuir contas mas já possuir produtos")
    void deveIgnorarCarteiraQuandoClienteJaPossuirProdutos() {
        Cliente clienteAtivo = clienteDominio(true);

        stubTransacaoDireta();
        when(gestorRepository.existePorLogin("admin.bigbank")).thenReturn(true);
        when(clienteRepository.buscarPorEmail(new Email("teste@bigbank.dev"))).thenReturn(Optional.of(clienteAtivo));
        when(contaRepository.listarPorCliente(clienteAtivo.getId())).thenReturn(List.of());
        when(produtoRepository.listarPorCliente(clienteAtivo.getId()))
                .thenReturn(List.of(seguroExemplo(clienteAtivo.getId())));

        DadosTesteSeedRunner runner = criarRunner(new Seed(true, adminValido(), clienteValido()), "dev");
        assertThatCode(runner::executarSeed).doesNotThrowAnyException();

        verify(contaRepository).listarPorCliente(clienteAtivo.getId());
        verify(produtoRepository).listarPorCliente(clienteAtivo.getId());
        verifyNoInteractions(
                autenticarUsuarioUseCase,
                gerenciarClienteUseCase,
                gerenciarContaUseCase,
                gerenciarProdutoUseCase
        );
    }
}
