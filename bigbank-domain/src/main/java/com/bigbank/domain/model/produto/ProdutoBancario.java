package com.bigbank.domain.model.produto;

import com.bigbank.domain.exception.ValidacaoException;

import java.util.Objects;
import java.util.UUID;

/**
 * Classe base selada para produtos financeiros contratados por um cliente.
 */
public abstract sealed class ProdutoBancario permits CartaoCredito, Emprestimo, Investimento, Seguro {

    private final UUID id;
    private final UUID clienteId;
    private boolean ativo;

    protected ProdutoBancario(UUID id, UUID clienteId, boolean ativo) {
        this.id = ValidacaoException.exigirNaoNulo(id, "id");
        this.clienteId = ValidacaoException.exigirNaoNulo(clienteId, "clienteId");
        this.ativo = ativo;
    }

    public abstract TipoProduto getTipoProduto();

    public abstract String getDescricao();

    public UUID getId() {
        return id;
    }

    public UUID getClienteId() {
        return clienteId;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void cancelar() {
        this.ativo = false;
    }

    protected final void desativarSemValidacao() {
        this.ativo = false;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ProdutoBancario outro)) {
            return false;
        }
        return Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
