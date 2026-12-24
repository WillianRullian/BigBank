package com.bigbank.application.port;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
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

    Pagina<Gestor> listarPaginado(boolean apenasAtivos, Paginacao paginacao);

    boolean existePorLogin(String login);

    boolean existePorMatriculaFuncional(String matriculaFuncional);
}
