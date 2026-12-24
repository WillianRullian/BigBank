package com.bigbank.application.usecase;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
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
import com.bigbank.domain.model.usuario.Usuario;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Caso de uso de autenticação multi-perfil (Gestor por login e Cliente por e-mail ou CPF) com verificação por hash.
 */
public class AutenticarUsuarioUseCase {

    private static final int TAMANHO_MINIMO_SENHA = 8;
    private static final Pattern FORMATO_CPF_CANDIDATO = Pattern.compile("^[0-9.\\-\\s]+$");
    private static final String DUMMY_BCRYPT_HASH =
            "$2a$12$R9h/cIPz0gi.URNNX3kh2OPST9/PgBkqquzi.Ss7KIUgO2t0jWMUW";

    private final ClienteRepository clienteRepository;
    private final GestorRepository gestorRepository;
    private final PasswordHasher passwordHasher;

    public AutenticarUsuarioUseCase(
            ClienteRepository clienteRepository,
            GestorRepository gestorRepository,
            PasswordHasher passwordHasher
    ) {
        this.clienteRepository = Objects.requireNonNull(clienteRepository, "clienteRepository");
        this.gestorRepository = Objects.requireNonNull(gestorRepository, "gestorRepository");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher");
    }

    public UsuarioAutenticado autenticar(String identificador, String senha) {
        if (identificador == null || identificador.isBlank() || senha == null || senha.isEmpty()) {
            throw new AutenticacaoException("Credenciais inválidas.");
        }

        String normalizado = identificador.trim();
        if (normalizado.contains("@")) {
            Cliente cliente = buscarClientePorEmail(normalizado)
                    .orElseThrow(() -> rejeitarUsuarioNaoEncontrado(senha));
            return autenticarUsuario(cliente, cliente.getEmail().valor(), senha);
        }

        if (pareceCpf(normalizado)) {
            Cliente cliente = buscarClientePorCpf(normalizado)
                    .orElseThrow(() -> rejeitarUsuarioNaoEncontrado(senha));
            return autenticarUsuario(cliente, cliente.getEmail().valor(), senha);
        }

        Gestor gestor = gestorRepository.buscarPorLogin(normalizado.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> rejeitarUsuarioNaoEncontrado(senha));
        return autenticarUsuario(gestor, gestor.getLogin(), senha);
    }

    public Gestor cadastrarGestor(String matriculaFuncional, String nome, String login, String senha) {
        validarForcaSenha(senha);
        String matriculaNormalizada = ValidacaoException.exigirTextoObrigatorio(
                matriculaFuncional, "matriculaFuncional");
        String loginNormalizado = ValidacaoException.exigirTextoObrigatorio(login, "login").toLowerCase(Locale.ROOT);
        if (gestorRepository.existePorMatriculaFuncional(matriculaNormalizada)) {
            throw new ConflitoNegocioException("Já existe gestor cadastrado com esta matrícula funcional.");
        }
        if (gestorRepository.existePorLogin(loginNormalizado)) {
            throw new ConflitoNegocioException("Já existe um gestor cadastrado com este login.");
        }
        String hash = passwordHasher.hash(senha);
        Gestor gestor = Gestor.criar(matriculaNormalizada, nome, loginNormalizado, hash);
        return gestorRepository.inserir(gestor);
    }

    public UsuarioAutenticado buscarSessaoAtual(UUID usuarioId, PerfilAcesso perfil) {
        if (usuarioId == null || perfil == null) {
            throw new AutenticacaoException("Sessão inválida ou usuário inativo.");
        }
        return switch (perfil) {
            case GESTOR -> gestorRepository.buscarPorId(usuarioId)
                    .filter(Gestor::isAtivo)
                    .map(g -> new UsuarioAutenticado(g.getId(), g.getLogin(), g.getNome(), g.getPerfil()))
                    .orElseThrow(() -> new AutenticacaoException("Sessão inválida ou usuário inativo."));
            case CLIENTE -> clienteRepository.buscarPorId(usuarioId)
                    .filter(Cliente::isAtivo)
                    .map(c -> new UsuarioAutenticado(c.getId(), c.getEmail().valor(), c.getNome(), c.getPerfil()))
                    .orElseThrow(() -> new AutenticacaoException("Sessão inválida ou usuário inativo."));
        };
    }

    public Pagina<Gestor> listarGestores(boolean apenasAtivos, Paginacao paginacao) {
        ValidacaoException.exigirNaoNulo(paginacao, "paginacao");
        return gestorRepository.listarPaginado(apenasAtivos, paginacao);
    }

    private UsuarioAutenticado autenticarUsuario(Usuario usuario, String identificadorCanonico, String senha) {
        boolean senhaValida = passwordHasher.matches(senha, usuario.getSenhaHash());
        if (!usuario.isAtivo() || !senhaValida) {
            throw new AutenticacaoException("Credenciais inválidas.");
        }
        return new UsuarioAutenticado(usuario.getId(), identificadorCanonico, usuario.getNome(), usuario.getPerfil());
    }

    private AutenticacaoException rejeitarUsuarioNaoEncontrado(String senha) {
        passwordHasher.matches(senha, DUMMY_BCRYPT_HASH);
        return new AutenticacaoException("Credenciais inválidas.");
    }

    private Optional<Cliente> buscarClientePorEmail(String email) {
        try {
            return clienteRepository.buscarPorEmail(new Email(email));
        } catch (ValidacaoException _) {
            return Optional.empty();
        }
    }

    private Optional<Cliente> buscarClientePorCpf(String cpf) {
        try {
            return clienteRepository.buscarPorCpf(new Cpf(cpf));
        } catch (ValidacaoException _) {
            return Optional.empty();
        }
    }

    private static boolean pareceCpf(String identificador) {
        return FORMATO_CPF_CANDIDATO.matcher(identificador).matches()
                && identificador.replaceAll("\\D", "").length() == 11;
    }

    static void validarForcaSenha(String senha) {
        ValidacaoException.exigir(
                senha != null && senha.length() >= TAMANHO_MINIMO_SENHA,
                "A senha deve conter no mínimo " + TAMANHO_MINIMO_SENHA + " caracteres."
        );
    }
}
