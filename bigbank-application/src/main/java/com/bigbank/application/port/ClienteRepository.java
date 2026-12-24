package com.bigbank.application.port;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClienteRepository {

    Cliente salvar(Cliente cliente);

    default Cliente inserir(Cliente cliente) {
        return salvar(cliente);
    }

    Optional<Cliente> buscarPorId(UUID id);

    Optional<Cliente> buscarPorCpf(Cpf cpf);

    Optional<Cliente> buscarPorEmail(Email email);

    List<Cliente> listarTodos(boolean apenasAtivos);

    Pagina<Cliente> listarPaginado(boolean apenasAtivos, Paginacao paginacao);

    boolean existePorCpf(Cpf cpf);

    boolean existePorEmail(Email email);
}
