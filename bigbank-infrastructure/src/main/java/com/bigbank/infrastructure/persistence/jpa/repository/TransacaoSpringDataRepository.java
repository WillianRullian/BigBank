package com.bigbank.infrastructure.persistence.jpa.repository;

import com.bigbank.infrastructure.persistence.jpa.entity.TransacaoJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface TransacaoSpringDataRepository
        extends JpaRepository<TransacaoJpaEntity, UUID>, JpaSpecificationExecutor<TransacaoJpaEntity> {
}
