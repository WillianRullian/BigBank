package com.bigbank.infrastructure.persistence.jpa.repository;

import com.bigbank.infrastructure.persistence.jpa.entity.ProdutoBancarioJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProdutoBancarioSpringDataRepository extends JpaRepository<ProdutoBancarioJpaEntity, UUID> {

    List<ProdutoBancarioJpaEntity> findAllByClienteId(UUID clienteId);
}
