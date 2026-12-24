package com.bigbank.application.port;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.domain.model.produto.ProdutoBancario;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProdutoRepository {

    ProdutoBancario salvar(ProdutoBancario produto);

    default ProdutoBancario inserir(ProdutoBancario produto) {
        return salvar(produto);
    }

    Optional<ProdutoBancario> buscarPorId(UUID id);

    List<ProdutoBancario> listarPorCliente(UUID clienteId);

    List<ProdutoBancario> listarTodos();

    Pagina<ProdutoBancario> listarPaginado(Paginacao paginacao);
}
