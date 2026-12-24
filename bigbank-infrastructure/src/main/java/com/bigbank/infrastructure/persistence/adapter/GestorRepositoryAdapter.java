package com.bigbank.infrastructure.persistence.adapter;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.port.GestorRepository;
import com.bigbank.domain.model.usuario.Gestor;
import com.bigbank.infrastructure.persistence.jpa.entity.GestorJpaEntity;
import com.bigbank.infrastructure.persistence.jpa.repository.GestorSpringDataRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class GestorRepositoryAdapter implements GestorRepository {

    private final GestorSpringDataRepository jpaRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    public GestorRepositoryAdapter(
            GestorSpringDataRepository jpaRepository,
            EntityManager entityManager,
            Clock clock
    ) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Gestor inserir(Gestor gestor) {
        GestorJpaEntity entity = toEntity(gestor, Instant.now(clock));
        entityManager.persist(entity);
        return toDomain(entity);
    }

    @Override
    @Transactional
    public Gestor salvar(Gestor gestor) {
        Optional<GestorJpaEntity> existente = jpaRepository.findById(gestor.getId());
        if (existente.isPresent()) {
            GestorJpaEntity entity = existente.get();
            entity.atualizarDados(
                    gestor.getMatriculaFuncional(),
                    gestor.getNome(),
                    gestor.getLogin(),
                    gestor.getSenhaHash(),
                    gestor.isAtivo()
            );
            return toDomain(jpaRepository.save(entity));
        }

        GestorJpaEntity entity = toEntity(gestor, Instant.now(clock));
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
    public Pagina<Gestor> listarPaginado(boolean apenasAtivos, Paginacao paginacao) {
        Pageable pageable = PaginacaoMapper.toPageable(paginacao, Sort.by(Sort.Direction.ASC, "nome", "id"));
        Page<GestorJpaEntity> page = apenasAtivos
                ? jpaRepository.findAllByAtivoTrue(pageable)
                : jpaRepository.findAll(pageable);
        return PaginacaoMapper.toPagina(page, GestorRepositoryAdapter::toDomain);
    }

    @Override
    public boolean existePorLogin(String login) {
        return jpaRepository.existsByLogin(login);
    }

    @Override
    public boolean existePorMatriculaFuncional(String matriculaFuncional) {
        return jpaRepository.existsByMatriculaFuncional(matriculaFuncional);
    }

    private static GestorJpaEntity toEntity(Gestor gestor, Instant criadoEm) {
        return new GestorJpaEntity(
                gestor.getId(),
                gestor.getMatriculaFuncional(),
                gestor.getNome(),
                gestor.getLogin(),
                gestor.getSenhaHash(),
                gestor.isAtivo(),
                criadoEm
        );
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
