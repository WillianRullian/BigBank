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
import com.bigbank.domain.model.usuario.Usuario;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Caso de uso de autenticação multi-perfil (Gestor por login e Cliente por e-mail ou CPF) com verificação por hash.
 */
public class AutenticarUsuarioUseCase {

    private static final int TAMANHO_MINIMO_SENHA = 8;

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
        Optional<Gestor> gestor = gestorRepository.buscarPorLogin(normalizado.toLowerCase(Locale.ROOT));
        if (gestor.isPresent()) {
            return autenticarUsuario(gestor.get(), gestor.get().getLogin(), senha);
        }

        Cliente cliente = buscarClientePorIdentificador(normalizado)
                .orElseThrow(() -> new AutenticacaoException("Credenciais inválidas."));
        return autenticarUsuario(cliente, cliente.getCpf().valor(), senha);
    }

    public Gestor cadastrarGestor(String matriculaFuncional, String nome, String login, String senha) {
        validarForcaSenha(senha);
        String loginNormalizado = ValidacaoException.exigirTextoObrigatorio(login, "login").toLowerCase(Locale.ROOT);
        if (gestorRepository.existePorLogin(loginNormalizado)) {
            throw new ConflitoNegocioException("Já existe um gestor cadastrado com este login.");
        }
        String hash = passwordHasher.hash(senha);
        Gestor gestor = Gestor.criar(matriculaFuncional, nome, loginNormalizado, hash);
        return gestorRepository.inserir(gestor);
    }

    private UsuarioAutenticado autenticarUsuario(Usuario usuario, String identificadorCanonico, String senha) {
        if (!usuario.isAtivo() || !passwordHasher.matches(senha, usuario.getSenhaHash())) {
            throw new AutenticacaoException("Credenciais inválidas.");
        }
        return new UsuarioAutenticado(usuario.getId(), identificadorCanonico, usuario.getNome(), usuario.getPerfil());
    }

    private Optional<Cliente> buscarClientePorIdentificador(String identificador) {
        if (identificador.contains("@")) {
            try {
                return clienteRepository.buscarPorEmail(new Email(identificador));
            } catch (ValidacaoException _) {
                return Optional.empty();
            }
        }
        try {
            return clienteRepository.buscarPorCpf(new Cpf(identificador));
        } catch (ValidacaoException _) {
            return Optional.empty();
        }
    }

    static void validarForcaSenha(String senha) {
        ValidacaoException.exigir(
                senha != null && senha.length() >= TAMANHO_MINIMO_SENHA,
                "A senha deve conter no mínimo " + TAMANHO_MINIMO_SENHA + " caracteres."
        );
    }
}
