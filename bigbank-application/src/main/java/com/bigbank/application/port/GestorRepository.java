package com.bigbank.application.port;

import com.bigbank.domain.model.usuario.Gestor;

import java.util.Optional;
import java.util.UUID;

public interface GestorRepository {

    Gestor salvar(Gestor gestor);

    default Gestor inserir(Gestor gestor) {
        return salvar(gestor);
    }

    Optional<Gestor> buscarPorId(UUID id);

    Optional<Gestor> buscarPorLogin(String login);

    boolean existePorLogin(String login);

    boolean existePorMatriculaFuncional(String matriculaFuncional);
}
