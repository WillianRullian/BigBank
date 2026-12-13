package com.bigbank.domain.model.conta;

/**
 * Classificação contábil dos lançamentos registrados no ledger da conta.
 */
public enum TipoTransacao {
    DEPOSITO,
    SAQUE,
    TAXA_SAQUE,
    TAXA_MANUTENCAO,
    RENDIMENTO,
    TRANSFERENCIA_ENVIADA,
    TRANSFERENCIA_RECEBIDA,
    PAGAMENTO_FATURA
}
