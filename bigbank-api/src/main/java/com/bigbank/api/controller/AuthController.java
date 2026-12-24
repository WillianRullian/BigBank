package com.bigbank.api.controller;

import com.bigbank.api.dto.AuthDtos.CriarGestorRequest;
import com.bigbank.api.dto.AuthDtos.GestorResponse;
import com.bigbank.api.dto.AuthDtos.LoginRequest;
import com.bigbank.api.dto.AuthDtos.LoginResponse;
import com.bigbank.api.dto.PaginaResponse;
import com.bigbank.api.security.AutenticacaoHelper;
import com.bigbank.api.security.JwtTokenService;
import com.bigbank.application.dto.AtorAutenticado;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.dto.UsuarioAutenticado;
import com.bigbank.application.usecase.AutenticarUsuarioUseCase;
import com.bigbank.domain.model.usuario.Gestor;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AutenticarUsuarioUseCase autenticarUseCase;
    private final JwtTokenService tokenService;
    private final AutenticacaoHelper auth;

    public AuthController(
            AutenticarUsuarioUseCase autenticarUseCase,
            JwtTokenService tokenService,
            AutenticacaoHelper auth
    ) {
        this.autenticarUseCase = autenticarUseCase;
        this.tokenService = tokenService;
        this.auth = auth;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        UsuarioAutenticado usuario = autenticarUseCase.autenticar(request.identificador(), request.senha());
        JwtTokenService.TokenEmitido token = tokenService.gerarToken(usuario);
        return new LoginResponse(token.accessToken(), "Bearer", token.expiresAt(), usuario);
    }

    @GetMapping("/me")
    public UsuarioAutenticado me(Authentication authentication) {
        AtorAutenticado ator = auth.extrairAtor(authentication);
        return autenticarUseCase.buscarSessaoAtual(ator.usuarioId(), ator.perfil());
    }

    @GetMapping("/gestores")
    public PaginaResponse<GestorResponse> listarGestores(
            @RequestParam(defaultValue = "true") boolean apenasAtivos,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PaginaResponse.from(
                autenticarUseCase.listarGestores(apenasAtivos, Paginacao.of(page, size)),
                GestorResponse::from
        );
    }

    @PostMapping("/gestores")
    @ResponseStatus(HttpStatus.CREATED)
    public GestorResponse criarGestor(@Valid @RequestBody CriarGestorRequest request) {
        Gestor g = autenticarUseCase.cadastrarGestor(
                request.matriculaFuncional(), request.nome(), request.login(), request.senha());
        return GestorResponse.from(g);
    }
}
