package com.bigbank.infrastructure.persistence.jpa.repository;

import com.bigbank.infrastructure.persistence.jpa.entity.ContaJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContaSpringDataRepository extends JpaRepository<ContaJpaEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ContaJpaEntity c WHERE c.numeroConta = :numeroConta")
    Optional<ContaJpaEntity> findByNumeroContaForUpdate(long numeroConta);

    Optional<ContaJpaEntity> findByNumeroConta(long numeroConta);

    List<ContaJpaEntity> findAllByClienteId(UUID clienteId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ContaJpaEntity c WHERE c.clienteId = :clienteId ORDER BY c.numeroConta ASC")
    List<ContaJpaEntity> findAllByClienteIdForUpdate(@Param("clienteId") UUID clienteId);

    @Query("SELECT c.tipo, COUNT(c), COALESCE(SUM(c.saldo), 0) FROM ContaJpaEntity c WHERE c.ativa = true GROUP BY c.tipo ORDER BY c.tipo ASC")
    List<Object[]> resumirAtivasPorTipo();
}
