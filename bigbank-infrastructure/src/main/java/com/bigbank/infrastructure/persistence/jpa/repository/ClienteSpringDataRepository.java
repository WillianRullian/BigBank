package com.bigbank.infrastructure.persistence.jpa.repository;

import com.bigbank.infrastructure.persistence.jpa.entity.ClienteJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClienteSpringDataRepository extends JpaRepository<ClienteJpaEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ClienteJpaEntity c WHERE c.id = :id")
    Optional<ClienteJpaEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<ClienteJpaEntity> findByCpf(String cpf);

    Optional<ClienteJpaEntity> findByEmail(String email);

    List<ClienteJpaEntity> findAllByAtivoTrue();

    Page<ClienteJpaEntity> findAllByAtivoTrue(Pageable pageable);

    long countByAtivoTrue();

    boolean existsByCpf(String cpf);

    boolean existsByEmail(String email);
}
