package com.bigbank.application.usecase;

import com.bigbank.application.dto.UsuarioAutenticado;
import com.bigbank.application.exception.AutenticacaoException;
import com.bigbank.application.exception.ConflitoNegocioException;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.GestorRepository;
import com.bigbank.application.port.PasswordHasher;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.model.usuario.Gestor;
import com.bigbank.domain.model.usuario.PerfilAcesso;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AutenticarUsuarioUseCase")
class AutenticarUsuarioUseCaseTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private GestorRepository gestorRepository;

    @Mock
    private PasswordHasher passwordHasher;

    private AutenticarUsuarioUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new AutenticarUsuarioUseCase(clienteRepository, gestorRepository, passwordHasher);
    }

    @Test
    @DisplayName("deve autenticar gestor ativo pelo login normalizado")
    void deveAutenticarGestorAtivo() {
        Gestor gestor = new Gestor(UUID.randomUUID(), "MAT-01", "Gerente Ana", "ana.gestora", "$2a$hash", true);
        when(gestorRepository.buscarPorLogin("ana.gestora")).thenReturn(Optional.of(gestor));
        when(passwordHasher.matches("SenhaForte123", "$2a$hash")).thenReturn(true);

        UsuarioAutenticado resultado = useCase.autenticar("  ANA.GESTORA  ", "SenhaForte123");

        assertThat(resultado.id()).isEqualTo(gestor.getId());
        assertThat(resultado.identificador()).isEqualTo("ana.gestora");
        assertThat(resultado.nome()).isEqualTo("Gerente Ana");
        assertThat(resultado.perfil()).isEqualTo(PerfilAcesso.GESTOR);
    }

    @Test
    @DisplayName("deve autenticar cliente ativo por email ou CPF")
    void deveAutenticarClientePorEmailOuCpf() {
        Cliente cliente = new Cliente(
                UUID.randomUUID(),
                "Maria Silva",
                new Cpf("52998224725"),
                LocalDate.of(1992, 5, 10),
                "Rua 1",
                "77999887766",
                new Email("maria@bigbank.com"),
                "$2a$cliente",
                true
        );

        when(clienteRepository.buscarPorEmail(new Email("maria@bigbank.com"))).thenReturn(Optional.of(cliente));
        when(passwordHasher.matches("Segredo@123", "$2a$cliente")).thenReturn(true);

        UsuarioAutenticado porEmail = useCase.autenticar("MARIA@BIGBANK.COM", "Segredo@123");
        assertThat(porEmail.perfil()).isEqualTo(PerfilAcesso.CLIENTE);
        assertThat(porEmail.identificador()).isEqualTo("maria@bigbank.com");

        when(clienteRepository.buscarPorCpf(new Cpf("52998224725"))).thenReturn(Optional.of(cliente));

        UsuarioAutenticado porCpf = useCase.autenticar("529.982.247-25", "Segredo@123");
        assertThat(porCpf.id()).isEqualTo(cliente.getId());
        assertThat(porCpf.identificador()).isEqualTo("maria@bigbank.com");
        verifyNoInteractions(gestorRepository);
    }

    @Test
    @DisplayName("deve rejeitar usuário inativo, senha incorreta ou credenciais vazias")
    void deveRejeitarCredenciaisInvalidasOuInativo() {
        Gestor inativo = new Gestor(UUID.randomUUID(), "MAT-02", "Inativo", "inativo", "$2a$hash", false);
        when(gestorRepository.buscarPorLogin("inativo")).thenReturn(Optional.of(inativo));
        when(passwordHasher.matches("12345678", "$2a$hash")).thenReturn(true);

        assertThatThrownBy(() -> useCase.autenticar("inativo", "12345678"))
                .isInstanceOf(AutenticacaoException.class);
        verify(passwordHasher).matches("12345678", "$2a$hash");
        assertThatThrownBy(() -> useCase.autenticar("  ", "12345678"))
                .isInstanceOf(AutenticacaoException.class);
        assertThatThrownBy(() -> useCase.autenticar("admin", ""))
                .isInstanceOf(AutenticacaoException.class);
    }

    @Test
    @DisplayName("deve cadastrar gestor validando unicidade de login e matrícula e força mínima de senha")
    void deveCadastrarGestorComHashESemConflito() {
        when(gestorRepository.existePorMatriculaFuncional("MAT-99")).thenReturn(false);
        when(gestorRepository.existePorLogin("carlos.adm")).thenReturn(false);
        when(passwordHasher.hash("SenhaSegura1")).thenReturn("hashed-pw");
        when(gestorRepository.inserir(any(Gestor.class))).thenAnswer(inv -> inv.getArgument(0));

        Gestor salvo = useCase.cadastrarGestor("MAT-99", "Carlos Admin", "Carlos.Adm", "SenhaSegura1");

        assertThat(salvo.getLogin()).isEqualTo("carlos.adm");
        assertThat(salvo.getSenhaHash()).isEqualTo("hashed-pw");
        verify(gestorRepository).inserir(any(Gestor.class));

        when(gestorRepository.existePorLogin("carlos.adm")).thenReturn(true);
        assertThatThrownBy(() -> useCase.cadastrarGestor("MAT-100", "Outro", "carlos.adm", "SenhaSegura1"))
                .isInstanceOf(ConflitoNegocioException.class);

        when(gestorRepository.existePorMatriculaFuncional("MAT-99")).thenReturn(true);
        assertThatThrownBy(() -> useCase.cadastrarGestor("  MAT-99  ", "Outro", "outro.adm", "SenhaSegura1"))
                .isInstanceOf(ConflitoNegocioException.class);
        verify(gestorRepository, never()).existePorLogin("outro.adm");

        assertThatThrownBy(() -> useCase.cadastrarGestor("MAT-101", "Fraca", "novo", "1234567"))
                .isInstanceOf(ValidacaoException.class);
    }

    @Test
    @DisplayName("deve rotear CPF formatado diretamente ao repositório de clientes sem consultar gestores")
    void deveRotearCpfFormatadoDiretamenteParaCliente() {
        Cliente cliente = new Cliente(
                UUID.randomUUID(),
                "Maria Silva",
                new Cpf("52998224725"),
                LocalDate.of(1992, 5, 10),
                "Rua 1",
                "77999887766",
                new Email("maria@bigbank.com"),
                "$2a$cliente",
                true
        );
        when(clienteRepository.buscarPorCpf(new Cpf("52998224725"))).thenReturn(Optional.of(cliente));
        when(passwordHasher.matches("Segredo@123", "$2a$cliente")).thenReturn(true);

        UsuarioAutenticado resultado = useCase.autenticar("529.982.247-25", "Segredo@123");

        assertThat(resultado.id()).isEqualTo(cliente.getId());
        assertThat(resultado.identificador()).isEqualTo("maria@bigbank.com");
        verify(clienteRepository).buscarPorCpf(new Cpf("52998224725"));
        verifyNoInteractions(gestorRepository);
    }

    @Test
    @DisplayName("deve rejeitar email inválido sem consultar repositório de gestores")
    void deveRejeitarEmailInvalidoSemConsultarGestor() {
        assertThatThrownBy(() -> useCase.autenticar("invalido@", "SenhaQualquer1"))
                .isInstanceOf(AutenticacaoException.class);

        verifyNoInteractions(gestorRepository);
        verifyNoInteractions(clienteRepository);
        verify(passwordHasher).matches(eq("SenhaQualquer1"), anyString());
    }

    @Test
    @DisplayName("deve rejeitar CPF inválido sem consultar repositório de gestores")
    void deveRejeitarCpfInvalidoSemConsultarGestor() {
        assertThatThrownBy(() -> useCase.autenticar("111.111.111-11", "SenhaQualquer1"))
                .isInstanceOf(AutenticacaoException.class);

        verifyNoInteractions(gestorRepository);
        verifyNoInteractions(clienteRepository);
        verify(passwordHasher).matches(eq("SenhaQualquer1"), anyString());
    }

    @Test
    @DisplayName("deve rejeitar CPF envolvido por lixo sem fazer fallback para repositório de clientes")
    void deveRejeitarCpfComLixoAoRedorSemConsultarCliente() {
        when(gestorRepository.buscarPorLogin("foo52998224725bar")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.autenticar("foo52998224725bar", "SenhaQualquer1"))
                .isInstanceOf(AutenticacaoException.class);

        verify(gestorRepository).buscarPorLogin("foo52998224725bar");
        verifyNoInteractions(clienteRepository);
        verify(passwordHasher).matches(eq("SenhaQualquer1"), anyString());
    }

    @Test
    @DisplayName("deve consultar gestorRepository primeiro quando login não for email nem CPF")
    void deveConsultarGestorPrimeiroParaLoginConvencional() {
        Gestor gestor = new Gestor(UUID.randomUUID(), "MAT-01", "Admin", "admin.bigbank", "$2a$hash", true);
        when(gestorRepository.buscarPorLogin("admin.bigbank")).thenReturn(Optional.of(gestor));
        when(passwordHasher.matches("Admin@BigBank2026", "$2a$hash")).thenReturn(true);

        UsuarioAutenticado resultado = useCase.autenticar("admin.bigbank", "Admin@BigBank2026");

        assertThat(resultado.perfil()).isEqualTo(PerfilAcesso.GESTOR);
        assertThat(resultado.identificador()).isEqualTo("admin.bigbank");

        InOrder ordem = inOrder(gestorRepository, clienteRepository);
        ordem.verify(gestorRepository).buscarPorLogin("admin.bigbank");
        verifyNoInteractions(clienteRepository);
    }
}
