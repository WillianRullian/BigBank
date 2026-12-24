package com.bigbank.infrastructure.persistence.jpa.repository;

import com.bigbank.infrastructure.persistence.jpa.entity.TransacaoJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TransacaoSpringDataRepository
        extends JpaRepository<TransacaoJpaEntity, UUID>, JpaSpecificationExecutor<TransacaoJpaEntity> {

    @Query("SELECT COUNT(t), COALESCE(SUM(t.valor), 0) FROM TransacaoJpaEntity t WHERE t.ocorridaEm >= :desde")
    List<Object[]> resumirDesde(@Param("desde") Instant desde);

    List<TransacaoJpaEntity> findTop5ByNumeroContaInOrderByOcorridaEmDescIdDesc(Collection<Long> numerosConta);
}
