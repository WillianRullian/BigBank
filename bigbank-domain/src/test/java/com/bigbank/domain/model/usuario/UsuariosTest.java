package com.bigbank.domain.model.usuario;

import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Entidades de Usuário (Cliente, Gestor e PerfilAcesso)")
class UsuariosTest {

    private static final Cpf CPF_VALIDO = new Cpf("52998224725");
    private static final Cpf OUTRO_CPF_VALIDO = new Cpf("11144477735");
    private static final Email EMAIL_VALIDO = new Email("maria.silva@bigbank.com");
    private static final LocalDate DATA_NASCIMENTO_VALIDA = LocalDate.of(1992, 8, 20);

    @Test
    @DisplayName("PerfilAcesso deve expor apenas GESTOR e CLIENTE")
    void deveConterPerfisEsperados() {
        assertThat(PerfilAcesso.values()).containsExactlyInAnyOrder(PerfilAcesso.GESTOR, PerfilAcesso.CLIENTE);
    }

    @Nested
    @DisplayName("Cliente")
    class ClienteTests {

        @Test
        @DisplayName("deve criar cliente ativo com UUID gerado e aceitar telefone com 10 ou 11 dígitos")
        void deveCriarClienteAtivoComSucesso() {
            Cliente celular = Cliente.criar(
                    "Maria Silva",
                    CPF_VALIDO,
                    DATA_NASCIMENTO_VALIDA,
                    "Av. Brasil, 100",
                    "(77) 99988-7766",
                    EMAIL_VALIDO,
                    "$2a$10$hashvalido"
            );
            Cliente fixo = Cliente.criar(
                    "João Souza",
                    OUTRO_CPF_VALIDO,
                    LocalDate.now(),
                    "Rua A, 10",
                    "(77) 3424-1234",
                    new Email("joao@bigbank.com"),
                    "$2a$10$hashvalido"
            );

            assertThat(celular.getId()).isNotNull();
            assertThat(celular.getNome()).isEqualTo("Maria Silva");
            assertThat(celular.getCpf()).isEqualTo(CPF_VALIDO);
            assertThat(celular.getDataNascimento()).isEqualTo(DATA_NASCIMENTO_VALIDA);
            assertThat(celular.getEndereco()).isEqualTo("Av. Brasil, 100");
            assertThat(celular.getEmail()).isEqualTo(EMAIL_VALIDO);
            assertThat(celular.getSenhaHash()).isEqualTo("$2a$10$hashvalido");
            assertThat(celular.isAtivo()).isTrue();
            assertThat(fixo.isAtivo()).isTrue();
        }

        @Test
        @DisplayName("deve atualizar dados cadastrais e controlar ativação e desativação")
        void deveAtualizarDadosEAlternarStatus() {
            Cliente cliente = Cliente.criar(
                    "Maria Silva",
                    CPF_VALIDO,
                    DATA_NASCIMENTO_VALIDA,
                    "Av. Brasil, 100",
                    "77999887766",
                    EMAIL_VALIDO,
                    "hash"
            );
            Email novoEmail = new Email("maria.nova@bigbank.com");

            cliente.atualizarDadosCadastrais("Maria Oliveira", "Rua Nova, 250", "(11) 98888-1122", novoEmail);

            assertThat(cliente.getNome()).isEqualTo("Maria Oliveira");
            assertThat(cliente.getEndereco()).isEqualTo("Rua Nova, 250");
            assertThat(cliente.getEmail()).isEqualTo(novoEmail);

            cliente.desativar();
            assertThat(cliente.isAtivo()).isFalse();

            cliente.ativar();
            assertThat(cliente.isAtivo()).isTrue();
        }

        @Test
        @DisplayName("deve basear equals e hashCode exclusivamente no CPF")
        void deveImplementarEqualsEHashCodePorCpf() {
            Cliente c1 = new Cliente(
                    UUID.randomUUID(), "Maria A", CPF_VALIDO, DATA_NASCIMENTO_VALIDA,
                    "End 1", "77999887766", EMAIL_VALIDO, "hash1", true
            );
            Cliente c2 = new Cliente(
                    UUID.randomUUID(), "Maria B", new Cpf("529.982.247-25"), LocalDate.of(1985, 1, 1),
                    "End 2", "1134241234", new Email("outro@bigbank.com"), "hash2", false
            );
            Cliente c3 = new Cliente(
                    c1.getId(), "Maria A", OUTRO_CPF_VALIDO, DATA_NASCIMENTO_VALIDA,
                    "End 1", "77999887766", EMAIL_VALIDO, "hash1", true
            );

            assertThat(c1).isEqualTo(c2);
            assertThat(c1.hashCode()).isEqualTo(c2.hashCode());
            assertThat(c1).isNotEqualTo(c3);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "123456789", "123456789012", "(77) 9999-888", "sem-digitos"})
        @DisplayName("deve rejeitar telefone inválido na criação e na atualização cadastral")
        void deveRejeitarTelefoneInvalido(String telefoneInvalido) {
            assertThatThrownBy(() -> Cliente.criar(
                    "Maria", CPF_VALIDO, DATA_NASCIMENTO_VALIDA, "End", telefoneInvalido, EMAIL_VALIDO, "hash"
            )).isInstanceOf(ValidacaoException.class);

            Cliente valido = Cliente.criar(
                    "Maria", CPF_VALIDO, DATA_NASCIMENTO_VALIDA, "End", "77999887766", EMAIL_VALIDO, "hash"
            );
            assertThatThrownBy(() -> valido.atualizarDadosCadastrais("Maria", "End", telefoneInvalido, EMAIL_VALIDO))
                    .isInstanceOf(ValidacaoException.class);
        }

        @Test
        @DisplayName("deve rejeitar campos obrigatórios nulos/em branco e data de nascimento futura")
        void deveRejeitarCamposObrigatoriosInvalidosEDataFutura() {
            LocalDate amanha = LocalDate.now().plusDays(1);

            assertThatThrownBy(() -> Cliente.criar(
                    " ", CPF_VALIDO, DATA_NASCIMENTO_VALIDA, "End", "77999887766", EMAIL_VALIDO, "hash"
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> Cliente.criar(
                    "Maria", null, DATA_NASCIMENTO_VALIDA, "End", "77999887766", EMAIL_VALIDO, "hash"
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> Cliente.criar(
                    "Maria", CPF_VALIDO, null, "End", "77999887766", EMAIL_VALIDO, "hash"
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> Cliente.criar(
                    "Maria", CPF_VALIDO, amanha, "End", "77999887766", EMAIL_VALIDO, "hash"
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> Cliente.criar(
                    "Maria", CPF_VALIDO, DATA_NASCIMENTO_VALIDA, "  ", "77999887766", EMAIL_VALIDO, "hash"
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> Cliente.criar(
                    "Maria", CPF_VALIDO, DATA_NASCIMENTO_VALIDA, "End", "77999887766", null, "hash"
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> Cliente.criar(
                    "Maria", CPF_VALIDO, DATA_NASCIMENTO_VALIDA, "End", "77999887766", EMAIL_VALIDO, ""
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> new Cliente(
                    null, "Maria", CPF_VALIDO, DATA_NASCIMENTO_VALIDA, "End", "77999887766", EMAIL_VALIDO, "hash", true
            )).isInstanceOf(ValidacaoException.class);
        }
    }

    @Nested
    @DisplayName("Gestor")
    class GestorTests {

        @Test
        @DisplayName("deve criar gestor ativo normalizando login com trim e lowercase")
        void deveCriarGestorNormalizandoLogin() {
            Gestor gestor = Gestor.criar("MAT-001", "Carlos Gerente", "  Admin.Agencia  ", "$2a$10$hash");

            assertThat(gestor.getId()).isNotNull();
            assertThat(gestor.getMatriculaFuncional()).isEqualTo("MAT-001");
            assertThat(gestor.getNome()).isEqualTo("Carlos Gerente");
            assertThat(gestor.getLogin()).isEqualTo("admin.agencia");
            assertThat(gestor.getSenhaHash()).isEqualTo("$2a$10$hash");
            assertThat(gestor.isAtivo()).isTrue();
        }

        @Test
        @DisplayName("deve basear equals e hashCode exclusivamente no login normalizado")
        void deveImplementarEqualsEHashCodePorLogin() {
            Gestor g1 = new Gestor(UUID.randomUUID(), "MAT-1", "Nome 1", "GESTOR.01", "h1", true);
            Gestor g2 = new Gestor(UUID.randomUUID(), "MAT-2", "Nome 2", " gestor.01 ", "h2", false);
            Gestor g3 = new Gestor(g1.getId(), "MAT-1", "Nome 1", "gestor.02", "h1", true);

            assertThat(g1).isEqualTo(g2);
            assertThat(g1.hashCode()).isEqualTo(g2.hashCode());
            assertThat(g1).isNotEqualTo(g3);
            assertThat(g2.isAtivo()).isFalse();
        }

        @Test
        @DisplayName("deve rejeitar campos obrigatórios nulos ou em branco")
        void deveRejeitarCamposInvalidos() {
            assertThatThrownBy(() -> Gestor.criar("", "Nome", "admin", "hash"))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Gestor.criar("MAT-1", "  ", "admin", "hash"))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Gestor.criar("MAT-1", "Nome", null, "hash"))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Gestor.criar("MAT-1", "Nome", "   ", "hash"))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Gestor.criar("MAT-1", "Nome", "admin", ""))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> new Gestor(null, "MAT-1", "Nome", "admin", "hash", true))
                    .isInstanceOf(ValidacaoException.class);
        }
    }
}
