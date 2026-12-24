package com.bigbank.api.controller;

import com.bigbank.api.dto.ClienteDtos.AtualizarClienteRequest;
import com.bigbank.api.dto.ClienteDtos.CadastrarClienteRequest;
import com.bigbank.api.dto.ClienteDtos.ClienteResponse;
import com.bigbank.api.dto.PaginaResponse;
import com.bigbank.api.security.AutenticacaoHelper;
import com.bigbank.application.dto.AtualizarClienteCommand;
import com.bigbank.application.dto.CadastrarClienteCommand;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.usecase.GerenciarClienteUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/clientes")
public class ClienteController {

    private final GerenciarClienteUseCase useCase;
    private final AutenticacaoHelper auth;

    public ClienteController(GerenciarClienteUseCase useCase, AutenticacaoHelper auth) {
        this.useCase = useCase;
        this.auth = auth;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClienteResponse cadastrar(@Valid @RequestBody CadastrarClienteRequest r) {
        return ClienteResponse.from(useCase.cadastrar(new CadastrarClienteCommand(
                r.nome(), r.cpf(), r.dataNascimento(), r.endereco(), r.telefone(), r.email(), r.senha())));
    }

    @GetMapping
    public PaginaResponse<ClienteResponse> listar(
            @RequestParam(defaultValue = "true") boolean apenasAtivos,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PaginaResponse.from(
                useCase.listarPaginado(apenasAtivos, Paginacao.of(page, size)),
                ClienteResponse::from
        );
    }

    @GetMapping("/{id}")
    public ClienteResponse buscar(@PathVariable UUID id, Authentication authentication) {
        auth.exigirAcessoAoTitular(authentication, id);
        return ClienteResponse.from(useCase.buscarPorId(id));
    }

    @PutMapping("/{id}")
    public ClienteResponse atualizar(
            @PathVariable UUID id, @Valid @RequestBody AtualizarClienteRequest r, Authentication authentication) {
        auth.exigirAcessoAoTitular(authentication, id);
        return ClienteResponse.from(useCase.atualizar(id,
                new AtualizarClienteCommand(r.nome(), r.endereco(), r.telefone(), r.email())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desativar(@PathVariable UUID id) {
        useCase.desativar(id);
    }
}
