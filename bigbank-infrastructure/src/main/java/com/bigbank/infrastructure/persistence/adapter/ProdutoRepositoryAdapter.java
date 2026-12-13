package com.bigbank.infrastructure.persistence.adapter;

import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.model.produto.Emprestimo;
import com.bigbank.domain.model.produto.Investimento;
import com.bigbank.domain.model.produto.ProdutoBancario;
import com.bigbank.domain.model.produto.Seguro;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;
import com.bigbank.infrastructure.persistence.jpa.entity.ProdutoBancarioJpaEntity;
import com.bigbank.infrastructure.persistence.jpa.repository.ProdutoBancarioSpringDataRepository;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ProdutoRepositoryAdapter implements ProdutoRepository {

    private final ProdutoBancarioSpringDataRepository jpaRepository;

    public ProdutoRepositoryAdapter(ProdutoBancarioSpringDataRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public ProdutoBancario salvar(ProdutoBancario produto) {
        return toDomain(jpaRepository.save(toEntity(produto)));
    }

    @Override
    public Optional<ProdutoBancario> buscarPorId(UUID id) {
        return jpaRepository.findById(id).map(ProdutoRepositoryAdapter::toDomain);
    }

    @Override
    public List<ProdutoBancario> listarPorCliente(UUID clienteId) {
        return jpaRepository.findAllByClienteId(clienteId).stream()
                .map(ProdutoRepositoryAdapter::toDomain)
                .toList();
    }

    @Override
    public List<ProdutoBancario> listarTodos() {
        return jpaRepository.findAll().stream()
                .map(ProdutoRepositoryAdapter::toDomain)
                .toList();
    }

    private static ProdutoBancarioJpaEntity toEntity(ProdutoBancario produto) {
        return switch (produto) {
            case CartaoCredito cc -> ProdutoBancarioJpaEntity.paraCartao(
                    cc.getId(),
                    cc.getClienteId(),
                    cc.isAtivo(),
                    cc.getValidade().toString(),
                    cc.getLimiteTotal().valor(),
                    cc.getFaturaAtual().valor()
            );
            case Emprestimo emp -> ProdutoBancarioJpaEntity.paraEmprestimo(
                    emp.getId(),
                    emp.getClienteId(),
                    emp.isAtivo(),
                    emp.getValorPrincipal().valor(),
                    emp.getTaxaJurosMensal().valorDecimal(),
                    emp.getParcelas(),
                    emp.getParcelasPagas()
            );
            case Investimento inv -> ProdutoBancarioJpaEntity.paraInvestimento(
                    inv.getId(),
                    inv.getClienteId(),
                    inv.isAtivo(),
                    inv.getNomeAtivo(),
                    inv.getValorInicial().valor(),
                    inv.getTaxaRendimentoMensal().valorDecimal()
            );
            case Seguro seg -> ProdutoBancarioJpaEntity.paraSeguro(
                    seg.getId(),
                    seg.getClienteId(),
                    seg.isAtivo(),
                    seg.getTipoSeguro(),
                    seg.getValorMensal().valor(),
                    seg.getCobertura().valor()
            );
        };
    }

    private static ProdutoBancario toDomain(ProdutoBancarioJpaEntity entity) {
        return switch (entity.getTipo()) {
            case CARTAO_CREDITO -> new CartaoCredito(
                    entity.getId(),
                    entity.getClienteId(),
                    YearMonth.parse(entity.getValidadeCartao()),
                    Dinheiro.de(entity.getLimiteTotal()),
                    Dinheiro.de(entity.getFaturaAtual()),
                    entity.isAtivo()
            );
            case EMPRESTIMO -> new Emprestimo(
                    entity.getId(),
                    entity.getClienteId(),
                    Dinheiro.de(entity.getValorPrincipal()),
                    TaxaPercentual.deDecimal(entity.getTaxaJurosMensal()),
                    entity.getParcelas(),
                    entity.getParcelasPagas(),
                    entity.isAtivo()
            );
            case INVESTIMENTO -> new Investimento(
                    entity.getId(),
                    entity.getClienteId(),
                    entity.getNomeAtivo(),
                    Dinheiro.de(entity.getValorInicial()),
                    TaxaPercentual.deDecimal(entity.getTaxaRendimentoMensal()),
                    entity.isAtivo()
            );
            case SEGURO -> new Seguro(
                    entity.getId(),
                    entity.getClienteId(),
                    entity.getTipoSeguro(),
                    Dinheiro.de(entity.getValorMensal()),
                    Dinheiro.de(entity.getCobertura()),
                    entity.isAtivo()
            );
        };
    }
}
