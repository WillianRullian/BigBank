package com.bigbank.infrastructure.persistence.jpa.repository;

import com.bigbank.infrastructure.persistence.jpa.entity.ProdutoBancarioJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProdutoBancarioSpringDataRepository extends JpaRepository<ProdutoBancarioJpaEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProdutoBancarioJpaEntity p WHERE p.id = :id")
    Optional<ProdutoBancarioJpaEntity> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProdutoBancarioJpaEntity p WHERE p.clienteId = :clienteId ORDER BY p.id ASC")
    List<ProdutoBancarioJpaEntity> findAllByClienteIdForUpdate(@Param("clienteId") UUID clienteId);

    List<ProdutoBancarioJpaEntity> findAllByClienteId(UUID clienteId);

    @Query("SELECT p.tipo, COUNT(p) FROM ProdutoBancarioJpaEntity p WHERE p.ativo = true GROUP BY p.tipo ORDER BY p.tipo ASC")
    List<Object[]> contarAtivosPorTipo();
}
