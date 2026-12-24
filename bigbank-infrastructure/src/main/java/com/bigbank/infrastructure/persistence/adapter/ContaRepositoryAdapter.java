package com.bigbank.infrastructure.persistence.adapter;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.conta.ContaPoupanca;
import com.bigbank.domain.model.conta.Transacao;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;
import com.bigbank.infrastructure.persistence.jpa.entity.ContaJpaEntity;
import com.bigbank.infrastructure.persistence.jpa.entity.TransacaoJpaEntity;
import com.bigbank.infrastructure.persistence.jpa.repository.ContaSpringDataRepository;
import com.bigbank.infrastructure.persistence.jpa.repository.TransacaoSpringDataRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ContaRepositoryAdapter implements ContaRepository {

    private final ContaSpringDataRepository contaJpaRepository;
    private final TransacaoSpringDataRepository transacaoJpaRepository;
    private final EntityManager entityManager;

    public ContaRepositoryAdapter(
            ContaSpringDataRepository contaJpaRepository,
            TransacaoSpringDataRepository transacaoJpaRepository,
            EntityManager entityManager
    ) {
        this.contaJpaRepository = contaJpaRepository;
        this.transacaoJpaRepository = transacaoJpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public Conta inserir(Conta conta) {
        ContaJpaEntity entity = toEntity(conta);
        entityManager.persist(entity);
        List<Transacao> pendentes = conta.getTransacoesPendentes();
        if (!pendentes.isEmpty()) {
            for (Transacao tx : pendentes) {
                entityManager.persist(toTransacaoEntity(tx));
            }
            conta.limparTransacoesPendentes();
        }
        return toDomain(entity);
    }

    @Override
    public Conta salvar(Conta conta) {
        ContaJpaEntity salvo = contaJpaRepository.save(toEntity(conta));
        List<Transacao> pendentes = conta.getTransacoesPendentes();
        if (!pendentes.isEmpty()) {
            List<TransacaoJpaEntity> transacoes = pendentes.stream()
                    .map(ContaRepositoryAdapter::toTransacaoEntity)
                    .toList();
            transacaoJpaRepository.saveAll(transacoes);
            conta.limparTransacoesPendentes();
        }
        return toDomain(salvo);
    }

    @Override
    public Optional<Conta> buscarPorId(UUID id) {
        return contaJpaRepository.findById(id).map(ContaRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<Conta> buscarPorNumero(long numeroConta) {
        Optional<ContaJpaEntity> encontrada = deveAplicarLockEscrita()
                ? contaJpaRepository.findByNumeroContaForUpdate(numeroConta)
                : contaJpaRepository.findByNumeroConta(numeroConta);
        return encontrada.map(ContaRepositoryAdapter::toDomain);
    }

    @Override
    public List<Conta> listarPorCliente(UUID clienteId) {
        List<ContaJpaEntity> contas = deveAplicarLockEscrita()
                ? contaJpaRepository.findAllByClienteIdForUpdate(clienteId)
                : contaJpaRepository.findAllByClienteId(clienteId);
        return contas.stream()
                .map(ContaRepositoryAdapter::toDomain)
                .toList();
    }

    private static boolean deveAplicarLockEscrita() {
        return TransactionSynchronizationManager.isActualTransactionActive()
                && !TransactionSynchronizationManager.isCurrentTransactionReadOnly();
    }

    @Override
    public List<Conta> listarTodas() {
        return contaJpaRepository.findAll().stream()
                .map(ContaRepositoryAdapter::toDomain)
                .toList();
    }

    @Override
    public Pagina<Conta> listarPaginado(Paginacao paginacao) {
        Pageable pageable = PaginacaoMapper.toPageable(paginacao, Sort.by(Sort.Direction.ASC, "numeroConta"));
        Page<ContaJpaEntity> page = contaJpaRepository.findAll(pageable);
        return PaginacaoMapper.toPagina(page, ContaRepositoryAdapter::toDomain);
    }

    @Override
    public long proximoNumeroConta() {
        Object result = entityManager.createNativeQuery("SELECT nextval('seq_numero_conta')").getSingleResult();
        return ((Number) result).longValue();
    }

    private static ContaJpaEntity toEntity(Conta conta) {
        return switch (conta) {
            case ContaCorrente cc -> new ContaJpaEntity(
                    cc.getId(),
                    cc.getNumeroConta(),
                    cc.getClienteId(),
                    cc.getTipo(),
                    cc.getSaldo().valor(),
                    cc.getLimiteChequeEspecial().valor(),
                    cc.getTaxaManutencaoMensal().valor(),
                    null,
                    null,
                    null,
                    cc.isAtiva(),
                    cc.getCriadaEm()
            );
            case ContaPoupanca cp -> new ContaJpaEntity(
                    cp.getId(),
                    cp.getNumeroConta(),
                    cp.getClienteId(),
                    cp.getTipo(),
                    cp.getSaldo().valor(),
                    null,
                    null,
                    cp.getTaxaRendimentoMensal().valorDecimal(),
                    cp.getDiaRendimento(),
                    cp.getDataUltimoRendimento(),
                    cp.isAtiva(),
                    cp.getCriadaEm()
            );
        };
    }

    private static Conta toDomain(ContaJpaEntity entity) {
        return switch (entity.getTipo()) {
            case CONTA_CORRENTE -> new ContaCorrente(
                    entity.getId(),
                    entity.getNumeroConta(),
                    entity.getClienteId(),
                    Dinheiro.de(entity.getSaldo()),
                    Dinheiro.de(entity.getLimiteChequeEspecial()),
                    Dinheiro.de(entity.getTaxaManutencaoMensal()),
                    entity.isAtiva(),
                    entity.getCriadaEm()
            );
            case CONTA_POUPANCA -> new ContaPoupanca(
                    entity.getId(),
                    entity.getNumeroConta(),
                    entity.getClienteId(),
                    Dinheiro.de(entity.getSaldo()),
                    TaxaPercentual.deDecimal(entity.getTaxaRendimentoMensal()),
                    entity.getDiaRendimento(),
                    entity.getDataUltimoRendimento(),
                    entity.isAtiva(),
                    entity.getCriadaEm()
            );
        };
    }

    private static TransacaoJpaEntity toTransacaoEntity(Transacao tx) {
        return new TransacaoJpaEntity(
                tx.id(),
                tx.numeroConta(),
                tx.tipo(),
                tx.valor().valor(),
                tx.saldoAnterior().valor(),
                tx.saldoPosterior().valor(),
                tx.descricao(),
                tx.referenciaTransferenciaId(),
                tx.ocorridaEm()
        );
    }
}
