package com.bigbank.domain.model.usuario;

import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Entidade de domínio que representa um cliente correntista do banco, identificado unicamente pelo CPF.
 */
public final class Cliente extends Usuario {

    private static final Pattern TELEFONE_CARACTERES_VALIDOS = Pattern.compile("[0-9()\\s+.-]+");

    private final Cpf cpf;
    private final LocalDate dataNascimento;
    private String endereco;
    private String telefone;
    private Email email;

    public Cliente(
            UUID id,
            String nome,
            Cpf cpf,
            LocalDate dataNascimento,
            String endereco,
            String telefone,
            Email email,
            String senhaHash,
            boolean ativo
    ) {
        super(id, nome, senhaHash, ativo);
        this.cpf = ValidacaoException.exigirNaoNulo(cpf, "cpf");
        this.dataNascimento = validarDataNascimento(dataNascimento);
        this.endereco = ValidacaoException.exigirTextoObrigatorio(endereco, "endereco");
        this.telefone = validarTelefone(telefone);
        this.email = ValidacaoException.exigirNaoNulo(email, "email");
    }

    public static Cliente criar(
            String nome,
            Cpf cpf,
            LocalDate dataNascimento,
            String endereco,
            String telefone,
            Email email,
            String senhaHash
    ) {
        return new Cliente(
                UUID.randomUUID(),
                nome,
                cpf,
                dataNascimento,
                endereco,
                telefone,
                email,
                senhaHash,
                true
        );
    }

    public void atualizarDadosCadastrais(String nome, String endereco, String telefone, Email email) {
        String nomeValidado = ValidacaoException.exigirTextoObrigatorio(nome, "nome");
        String enderecoValidado = ValidacaoException.exigirTextoObrigatorio(endereco, "endereco");
        String telefoneValidado = validarTelefone(telefone);
        Email emailValidado = ValidacaoException.exigirNaoNulo(email, "email");

        atualizarNome(nomeValidado);
        this.endereco = enderecoValidado;
        this.telefone = telefoneValidado;
        this.email = emailValidado;
    }

    public Cpf getCpf() {
        return cpf;
    }

    public LocalDate getDataNascimento() {
        return dataNascimento;
    }

    public String getEndereco() {
        return endereco;
    }

    public String getTelefone() {
        return telefone;
    }

    public Email getEmail() {
        return email;
    }

    @Override
    public PerfilAcesso getPerfil() {
        return PerfilAcesso.CLIENTE;
    }

    private static LocalDate validarDataNascimento(LocalDate dataNascimento) {
        ValidacaoException.exigirNaoNulo(dataNascimento, "dataNascimento");
        ValidacaoException.exigir(
                !dataNascimento.isAfter(LocalDate.now()),
                "Data de nascimento não pode ser futura."
        );
        return dataNascimento;
    }

    private static String validarTelefone(String telefone) {
        String limpo = ValidacaoException.exigirTextoObrigatorio(telefone, "telefone");
        ValidacaoException.exigir(
                TELEFONE_CARACTERES_VALIDOS.matcher(limpo).matches(),
                "Telefone contém caracteres inválidos."
        );
        String digitos = limpo.replaceAll("\\D", "");
        ValidacaoException.exigir(
                digitos.length() == 10 || digitos.length() == 11,
                "Telefone deve conter 10 ou 11 dígitos."
        );
        return limpo;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Cliente outro)) {
            return false;
        }
        return Objects.equals(cpf, outro.cpf);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(cpf);
    }
}
