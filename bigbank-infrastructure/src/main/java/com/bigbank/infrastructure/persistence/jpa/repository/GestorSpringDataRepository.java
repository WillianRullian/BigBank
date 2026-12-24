package com.bigbank.infrastructure.persistence.jpa.repository;

import com.bigbank.infrastructure.persistence.jpa.entity.GestorJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GestorSpringDataRepository extends JpaRepository<GestorJpaEntity, UUID> {

    Optional<GestorJpaEntity> findByLogin(String login);

    Page<GestorJpaEntity> findAllByAtivoTrue(Pageable pageable);

    boolean existsByLogin(String login);

    boolean existsByMatriculaFuncional(String matriculaFuncional);
}
