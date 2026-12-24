package com.bigbank.api.controller;

import com.bigbank.api.dto.DashboardDtos.DashboardClienteResponse;
import com.bigbank.api.dto.DashboardDtos.DashboardGestorResponse;
import com.bigbank.api.security.AutenticacaoHelper;
import com.bigbank.application.usecase.ConsultarDashboardUseCase;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final ConsultarDashboardUseCase useCase;
    private final AutenticacaoHelper auth;

    public DashboardController(ConsultarDashboardUseCase useCase, AutenticacaoHelper auth) {
        this.useCase = useCase;
        this.auth = auth;
    }

    @GetMapping("/cliente/{clienteId}")
    public DashboardClienteResponse cliente(@PathVariable UUID clienteId, Authentication authentication) {
        return DashboardClienteResponse.from(
                useCase.consultarDashboardCliente(clienteId, auth.extrairAtor(authentication))
        );
    }

    @GetMapping("/gestor")
    public DashboardGestorResponse gestor() {
        return DashboardGestorResponse.from(useCase.consultarDashboardGestor());
    }
}
