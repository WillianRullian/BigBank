package com.bigbank.infrastructure.persistence.adapter;

import com.bigbank.application.port.GestorRepository;
import com.bigbank.domain.model.usuario.Gestor;
import com.bigbank.infrastructure.persistence.jpa.entity.GestorJpaEntity;
import com.bigbank.infrastructure.persistence.jpa.repository.GestorSpringDataRepository;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class GestorRepositoryAdapter implements GestorRepository {

    private final GestorSpringDataRepository jpaRepository;
    private final Clock clock;

    public GestorRepositoryAdapter(GestorSpringDataRepository jpaRepository, Clock clock) {
        this.jpaRepository = jpaRepository;
        this.clock = clock;
    }

    @Override
    public Gestor salvar(Gestor gestor) {
        Instant criadoEm = jpaRepository.findById(gestor.getId())
                .map(GestorJpaEntity::getCriadoEm)
                .orElseGet(() -> Instant.now(clock));

        GestorJpaEntity entity = new GestorJpaEntity(
                gestor.getId(),
                gestor.getMatriculaFuncional(),
                gestor.getNome(),
                gestor.getLogin(),
                gestor.getSenhaHash(),
                gestor.isAtivo(),
                criadoEm
        );
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<Gestor> buscarPorId(UUID id) {
        return jpaRepository.findById(id).map(GestorRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<Gestor> buscarPorLogin(String login) {
        return jpaRepository.findByLogin(login).map(GestorRepositoryAdapter::toDomain);
    }

    @Override
    public boolean existePorLogin(String login) {
        return jpaRepository.existsByLogin(login);
    }

    @Override
    public boolean existePorMatriculaFuncional(String matriculaFuncional) {
        return jpaRepository.existsByMatriculaFuncional(matriculaFuncional);
    }

    private static Gestor toDomain(GestorJpaEntity entity) {
        return new Gestor(
                entity.getId(),
                entity.getMatriculaFuncional(),
                entity.getNome(),
                entity.getLogin(),
                entity.getSenhaHash(),
                entity.isAtivo()
        );
    }
}
