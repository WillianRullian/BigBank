package com.bigbank.infrastructure.persistence.adapter;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.port.TransacaoRepository;
import com.bigbank.domain.model.conta.TipoTransacao;
import com.bigbank.domain.model.conta.Transacao;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.infrastructure.persistence.jpa.entity.TransacaoJpaEntity;
import com.bigbank.infrastructure.persistence.jpa.repository.TransacaoSpringDataRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Repository
public class TransacaoRepositoryAdapter implements TransacaoRepository {

    private static final Sort ORDENACAO_EXTRATO = Sort.by(Sort.Direction.DESC, "ocorridaEm")
            .and(Sort.by(Sort.Direction.DESC, "id"));

    private final TransacaoSpringDataRepository jpaRepository;

    public TransacaoRepositoryAdapter(TransacaoSpringDataRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<Transacao> listarPorConta(long numeroConta, Instant inicio, Instant fim, TipoTransacao tipo) {
        Specification<TransacaoJpaEntity> spec = criarSpecification(numeroConta, inicio, fim, tipo);
        return jpaRepository.findAll(spec, ORDENACAO_EXTRATO).stream()
                .map(TransacaoRepositoryAdapter::toDomain)
                .toList();
    }

    @Override
    public Pagina<Transacao> listarPorContaPaginado(
            long numeroConta,
            Instant inicio,
            Instant fim,
            TipoTransacao tipo,
            Paginacao paginacao
    ) {
        Specification<TransacaoJpaEntity> spec = criarSpecification(numeroConta, inicio, fim, tipo);
        Pageable pageable = PaginacaoMapper.toPageable(paginacao, ORDENACAO_EXTRATO);
        Page<TransacaoJpaEntity> page = jpaRepository.findAll(spec, pageable);
        return PaginacaoMapper.toPagina(page, TransacaoRepositoryAdapter::toDomain);
    }

    private static Specification<TransacaoJpaEntity> criarSpecification(
            long numeroConta,
            Instant inicio,
            Instant fim,
            TipoTransacao tipo
    ) {
        return (root, _, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("numeroConta"), numeroConta));
            if (inicio != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("ocorridaEm"), inicio));
            }
            if (fim != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("ocorridaEm"), fim));
            }
            if (tipo != null) {
                predicates.add(cb.equal(root.get("tipo"), tipo));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Transacao toDomain(TransacaoJpaEntity entity) {
        return new Transacao(
                entity.getId(),
                entity.getNumeroConta(),
                entity.getTipo(),
                Dinheiro.de(entity.getValor()),
                Dinheiro.de(entity.getSaldoAnterior()),
                Dinheiro.de(entity.getSaldoPosterior()),
                entity.getDescricao(),
                entity.getReferenciaTransferenciaId(),
                entity.getOcorridaEm()
        );
    }
}
