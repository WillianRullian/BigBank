package com.bigbank.application.port;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.domain.model.conta.Conta;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContaRepository {

    Conta salvar(Conta conta);

    default Conta inserir(Conta conta) {
        return salvar(conta);
    }

    Optional<Conta> buscarPorId(UUID id);

    Optional<Conta> buscarPorNumero(long numeroConta);

    List<Conta> listarPorCliente(UUID clienteId);

    List<Conta> listarTodas();

    Pagina<Conta> listarPaginado(Paginacao paginacao);

    long proximoNumeroConta();
}
