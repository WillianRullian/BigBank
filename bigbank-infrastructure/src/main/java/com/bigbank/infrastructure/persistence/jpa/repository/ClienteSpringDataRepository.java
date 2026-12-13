package com.bigbank.infrastructure.persistence.jpa.repository;

import com.bigbank.infrastructure.persistence.jpa.entity.ClienteJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClienteSpringDataRepository extends JpaRepository<ClienteJpaEntity, UUID> {

    Optional<ClienteJpaEntity> findByCpf(String cpf);

    Optional<ClienteJpaEntity> findByEmail(String email);

    List<ClienteJpaEntity> findAllByAtivoTrue();

    boolean existsByCpf(String cpf);

    boolean existsByEmail(String email);
}
