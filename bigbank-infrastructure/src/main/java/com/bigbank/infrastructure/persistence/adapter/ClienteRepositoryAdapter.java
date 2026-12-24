package com.bigbank.infrastructure.persistence.adapter;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;
import com.bigbank.infrastructure.persistence.jpa.entity.ClienteJpaEntity;
import com.bigbank.infrastructure.persistence.jpa.repository.ClienteSpringDataRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ClienteRepositoryAdapter implements ClienteRepository {

    private final ClienteSpringDataRepository jpaRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    public ClienteRepositoryAdapter(
            ClienteSpringDataRepository jpaRepository,
            EntityManager entityManager,
            Clock clock
    ) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Cliente inserir(Cliente cliente) {
        ClienteJpaEntity entity = toEntity(cliente, Instant.now(clock));
        entityManager.persist(entity);
        return toDomain(entity);
    }

    @Override
    @Transactional
    public Cliente salvar(Cliente cliente) {
        Optional<ClienteJpaEntity> existente = jpaRepository.findById(cliente.getId());
        if (existente.isPresent()) {
            ClienteJpaEntity entity = existente.get();
            entity.atualizarDados(
                    cliente.getNome(),
                    cliente.getCpf().valor(),
                    cliente.getDataNascimento(),
                    cliente.getEndereco(),
                    cliente.getTelefone(),
                    cliente.getEmail().valor(),
                    cliente.getSenhaHash(),
                    cliente.isAtivo()
            );
            return toDomain(jpaRepository.save(entity));
        }

        ClienteJpaEntity entity = toEntity(cliente, Instant.now(clock));
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<Cliente> buscarPorId(UUID id) {
        Optional<ClienteJpaEntity> encontrado = deveAplicarLockEscrita()
                ? jpaRepository.findByIdForUpdate(id)
                : jpaRepository.findById(id);
        return encontrado.map(ClienteRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<Cliente> buscarPorCpf(Cpf cpf) {
        return jpaRepository.findByCpf(cpf.valor()).map(ClienteRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<Cliente> buscarPorEmail(Email email) {
        return jpaRepository.findByEmail(email.valor()).map(ClienteRepositoryAdapter::toDomain);
    }

    @Override
    public List<Cliente> listarTodos(boolean apenasAtivos) {
        List<ClienteJpaEntity> lista = apenasAtivos ? jpaRepository.findAllByAtivoTrue() : jpaRepository.findAll();
        return lista.stream().map(ClienteRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Pagina<Cliente> listarPaginado(boolean apenasAtivos, Paginacao paginacao) {
        Pageable pageable = PaginacaoMapper.toPageable(paginacao, Sort.by(Sort.Direction.ASC, "nome", "id"));
        Page<ClienteJpaEntity> page = apenasAtivos
                ? jpaRepository.findAllByAtivoTrue(pageable)
                : jpaRepository.findAll(pageable);
        return PaginacaoMapper.toPagina(page, ClienteRepositoryAdapter::toDomain);
    }

    @Override
    public boolean existePorCpf(Cpf cpf) {
        return jpaRepository.existsByCpf(cpf.valor());
    }

    @Override
    public boolean existePorEmail(Email email) {
        return jpaRepository.existsByEmail(email.valor());
    }

    private static boolean deveAplicarLockEscrita() {
        return TransactionSynchronizationManager.isActualTransactionActive()
                && !TransactionSynchronizationManager.isCurrentTransactionReadOnly();
    }

    private static ClienteJpaEntity toEntity(Cliente cliente, Instant criadoEm) {
        return new ClienteJpaEntity(
                cliente.getId(),
                cliente.getNome(),
                cliente.getCpf().valor(),
                cliente.getDataNascimento(),
                cliente.getEndereco(),
                cliente.getTelefone(),
                cliente.getEmail().valor(),
                cliente.getSenhaHash(),
                cliente.isAtivo(),
                criadoEm
        );
    }

    private static Cliente toDomain(ClienteJpaEntity entity) {
        return new Cliente(
                entity.getId(),
                entity.getNome(),
                new Cpf(entity.getCpf()),
                entity.getDataNascimento(),
                entity.getEndereco(),
                entity.getTelefone(),
                new Email(entity.getEmail()),
                entity.getSenhaHash(),
                entity.isAtivo()
        );
    }
}
