package com.bigbank.domain.model.conta;

import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro imutável de um lançamento no livro-razão (ledger) de uma conta bancária.
 */
public record Transacao(
        UUID id,
        long numeroConta,
        TipoTransacao tipo,
        Dinheiro valor,
        Dinheiro saldoAnterior,
        Dinheiro saldoPosterior,
        String descricao,
        UUID referenciaTransferenciaId,
        Instant ocorridaEm
) {

    public Transacao {
        ValidacaoException.exigirNaoNulo(id, "id");
        ValidacaoException.exigir(numeroConta > 0, "Número da conta deve ser positivo.");
        ValidacaoException.exigirNaoNulo(tipo, "tipo");
        ValidacaoException.exigirNaoNulo(valor, "valor").exigirPositivo("valor");
        ValidacaoException.exigirNaoNulo(saldoAnterior, "saldoAnterior");
        ValidacaoException.exigirNaoNulo(saldoPosterior, "saldoPosterior");
        descricao = ValidacaoException.exigirTextoObrigatorio(descricao, "descricao");
        ValidacaoException.exigirNaoNulo(ocorridaEm, "ocorridaEm");
    }
}
