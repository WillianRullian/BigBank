package com.bigbank.domain.model.conta;

import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.SaldoInsuficienteException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Agregado raiz selado para contas bancárias, responsável por manter consistência de saldo e ledger de transações.
 */
public abstract sealed class Conta permits ContaCorrente, ContaPoupanca {

    private static final TaxaPercentual TAXA_SAQUE = TaxaPercentual.dePercentual(new BigDecimal("0.2"));

    private final UUID id;
    private final long numeroConta;
    private final UUID clienteId;
    private Dinheiro saldo;
    private boolean ativa;
    private final Instant criadaEm;
    private final List<Transacao> transacoesPendentes = new ArrayList<>();

    protected Conta(
            UUID id,
            long numeroConta,
            UUID clienteId,
            Dinheiro saldo,
            boolean ativa,
            Instant criadaEm
    ) {
        this.id = ValidacaoException.exigirNaoNulo(id, "id");
        ValidacaoException.exigir(numeroConta > 0, "Número da conta deve ser positivo.");
        this.numeroConta = numeroConta;
        this.clienteId = ValidacaoException.exigirNaoNulo(clienteId, "clienteId");
        this.saldo = ValidacaoException.exigirNaoNulo(saldo, "saldo");
        this.ativa = ativa;
        this.criadaEm = ValidacaoException.exigirNaoNulo(criadaEm, "criadaEm");
    }

    public abstract TipoConta getTipo();

    public abstract Dinheiro saldoDisponivelParaSaque();

    public void depositar(Dinheiro valor, Instant ocorridaEm) {
        exigirContaAtiva();
        Dinheiro valorValidado = exigirValorPositivo(valor);
        ValidacaoException.exigirNaoNulo(ocorridaEm, "ocorridaEm");

        registrarCredito(TipoTransacao.DEPOSITO, valorValidado, "Depósito em conta", null, ocorridaEm);
    }

    /**
     * Realiza saque aplicando tarifa de 0,2% ({@code HALF_EVEN}) em lançamento contábil separado quando positiva.
     */
    public void sacar(Dinheiro valor, Instant ocorridaEm) {
        exigirContaAtiva();
        Dinheiro valorValidado = exigirValorPositivo(valor);
        ValidacaoException.exigirNaoNulo(ocorridaEm, "ocorridaEm");

        Dinheiro taxa = valorValidado.multiplicar(TAXA_SAQUE.valorDecimal());
        Dinheiro totalDebito = valorValidado.somar(taxa);
        exigirSaldoDisponivel(totalDebito);

        registrarDebito(TipoTransacao.SAQUE, valorValidado, "Saque em conta", null, ocorridaEm);
        if (taxa.isPositivo()) {
            registrarDebito(TipoTransacao.TAXA_SAQUE, taxa, "Taxa de saque (0,2%)", null, ocorridaEm);
        }
    }

    public void debitarTransferencia(Dinheiro valor, UUID transferenciaId, String descricao, Instant ocorridaEm) {
        exigirContaAtiva();
        Dinheiro valorValidado = exigirValorPositivo(valor);
        ValidacaoException.exigirNaoNulo(transferenciaId, "transferenciaId");
        String descricaoValidada = ValidacaoException.exigirTextoObrigatorio(descricao, "descricao");
        ValidacaoException.exigirNaoNulo(ocorridaEm, "ocorridaEm");

        exigirSaldoDisponivel(valorValidado);
        registrarDebito(TipoTransacao.TRANSFERENCIA_ENVIADA, valorValidado, descricaoValidada, transferenciaId, ocorridaEm);
    }

    public void creditarTransferencia(Dinheiro valor, UUID transferenciaId, String descricao, Instant ocorridaEm) {
        exigirContaAtiva();
        Dinheiro valorValidado = exigirValorPositivo(valor);
        ValidacaoException.exigirNaoNulo(transferenciaId, "transferenciaId");
        String descricaoValidada = ValidacaoException.exigirTextoObrigatorio(descricao, "descricao");
        ValidacaoException.exigirNaoNulo(ocorridaEm, "ocorridaEm");

        registrarCredito(TipoTransacao.TRANSFERENCIA_RECEBIDA, valorValidado, descricaoValidada, transferenciaId, ocorridaEm);
    }

    public void debitarPagamentoFatura(Dinheiro valor, UUID cartaoId, String descricao, Instant ocorridaEm) {
        exigirContaAtiva();
        Dinheiro valorValidado = exigirValorPositivo(valor);
        ValidacaoException.exigirNaoNulo(cartaoId, "cartaoId");
        String descricaoValidada = ValidacaoException.exigirTextoObrigatorio(descricao, "descricao");
        ValidacaoException.exigirNaoNulo(ocorridaEm, "ocorridaEm");

        exigirSaldoDisponivel(valorValidado);
        registrarDebito(TipoTransacao.PAGAMENTO_FATURA, valorValidado, descricaoValidada, cartaoId, ocorridaEm);
    }

    /**
     * Encerra a conta somente quando o saldo estiver zerado.
     */
    public void desativar() {
        if (!ativa) {
            return;
        }
        if (!saldo.isZero()) {
            throw new RegraNegocioException(
                    "Não é possível encerrar conta com saldo diferente de zero (" + saldo.valor() + ")."
            );
        }
        this.ativa = false;
    }

    public List<Transacao> getTransacoesPendentes() {
        return List.copyOf(transacoesPendentes);
    }

    public void limparTransacoesPendentes() {
        transacoesPendentes.clear();
    }

    public UUID getId() {
        return id;
    }

    public long getNumeroConta() {
        return numeroConta;
    }

    public UUID getClienteId() {
        return clienteId;
    }

    public Dinheiro getSaldo() {
        return saldo;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    protected final void exigirContaAtiva() {
        if (!ativa) {
            throw new RegraNegocioException("Operação não permitida para conta inativa.");
        }
    }

    protected final void exigirSaldoDisponivel(Dinheiro valorNecessario) {
        if (valorNecessario.isMaiorQue(saldoDisponivelParaSaque())) {
            throw new SaldoInsuficienteException(
                    "Saldo insuficiente para a operação. Necessário: " + valorNecessario.valor()
                            + ", disponível: " + saldoDisponivelParaSaque().valor()
            );
        }
    }

    protected final void registrarCredito(
            TipoTransacao tipo,
            Dinheiro valor,
            String descricao,
            UUID referenciaTransferenciaId,
            Instant ocorridaEm
    ) {
        registrarMovimentacao(tipo, valor, this.saldo.somar(valor), descricao, referenciaTransferenciaId, ocorridaEm);
    }

    protected final void registrarDebito(
            TipoTransacao tipo,
            Dinheiro valor,
            String descricao,
            UUID referenciaTransferenciaId,
            Instant ocorridaEm
    ) {
        registrarMovimentacao(tipo, valor, this.saldo.subtrair(valor), descricao, referenciaTransferenciaId, ocorridaEm);
    }

    private void registrarMovimentacao(
            TipoTransacao tipo,
            Dinheiro valor,
            Dinheiro novoSaldo,
            String descricao,
            UUID referenciaTransferenciaId,
            Instant ocorridaEm
    ) {
        Dinheiro saldoAnterior = this.saldo;
        this.saldo = novoSaldo;
        this.transacoesPendentes.add(new Transacao(
                UUID.randomUUID(),
                this.numeroConta,
                tipo,
                valor,
                saldoAnterior,
                novoSaldo,
                descricao,
                referenciaTransferenciaId,
                ocorridaEm
        ));
    }

    private static Dinheiro exigirValorPositivo(Dinheiro valor) {
        return ValidacaoException.exigirNaoNulo(valor, "valor").exigirPositivo("valor");
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Conta outra)) {
            return false;
        }
        return numeroConta == outra.numeroConta;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(numeroConta);
    }
}
