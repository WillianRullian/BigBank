package com.bigbank.api.controller;

import com.bigbank.api.dto.ContaDtos.AbrirContaCorrenteRequest;
import com.bigbank.api.dto.ContaDtos.AbrirContaPoupancaRequest;
import com.bigbank.api.dto.ContaDtos.ContaResponse;
import com.bigbank.api.dto.ContaDtos.RendimentoResponse;
import com.bigbank.api.dto.ContaDtos.TransacaoResponse;
import com.bigbank.api.dto.ContaDtos.TransferenciaRequest;
import com.bigbank.api.dto.ContaDtos.TransferenciaResponse;
import com.bigbank.api.dto.ContaDtos.ValorOperacaoRequest;
import com.bigbank.api.security.AutenticacaoHelper;
import com.bigbank.application.dto.TransferirCommand;
import com.bigbank.application.usecase.GerenciarContaUseCase;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.TipoTransacao;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/contas")
public class ContaController {

    private final GerenciarContaUseCase useCase;
    private final AutenticacaoHelper auth;

    public ContaController(GerenciarContaUseCase useCase, AutenticacaoHelper auth) {
        this.useCase = useCase;
        this.auth = auth;
    }

    @PostMapping("/corrente")
    @ResponseStatus(HttpStatus.CREATED)
    public ContaResponse abrirCorrente(@Valid @RequestBody AbrirContaCorrenteRequest r) {
        return ContaResponse.from(useCase.abrirContaCorrente(
                r.clienteId(), r.limiteChequeEspecial(), r.taxaManutencaoMensal()));
    }

    @PostMapping("/poupanca")
    @ResponseStatus(HttpStatus.CREATED)
    public ContaResponse abrirPoupanca(@Valid @RequestBody AbrirContaPoupancaRequest r) {
        return ContaResponse.from(useCase.abrirContaPoupanca(
                r.clienteId(), r.taxaRendimentoPercentual(), r.diaRendimento()));
    }

    @GetMapping
    public List<ContaResponse> listarTodas() {
        return useCase.listarTodas().stream().map(ContaResponse::from).toList();
    }

    @GetMapping("/cliente/{clienteId}")
    public List<ContaResponse> listarPorCliente(@PathVariable UUID clienteId, Authentication authentication) {
        auth.exigirAcessoAoTitular(authentication, clienteId);
        return useCase.listarPorCliente(clienteId).stream().map(ContaResponse::from).toList();
    }

    @GetMapping("/{numero}")
    public ContaResponse buscar(@PathVariable long numero, Authentication authentication) {
        return ContaResponse.from(carregarAutorizada(numero, authentication));
    }

    @PostMapping("/{numero}/depositos")
    public ContaResponse depositar(
            @PathVariable long numero, @Valid @RequestBody ValorOperacaoRequest r, Authentication authentication) {
        carregarAutorizada(numero, authentication);
        return ContaResponse.from(useCase.depositar(numero, r.valor()));
    }

    @PostMapping("/{numero}/saques")
    public ContaResponse sacar(
            @PathVariable long numero, @Valid @RequestBody ValorOperacaoRequest r, Authentication authentication) {
        carregarAutorizada(numero, authentication);
        return ContaResponse.from(useCase.sacar(numero, r.valor()));
    }

    @PostMapping("/transferencias")
    public TransferenciaResponse transferir(
            @Valid @RequestBody TransferenciaRequest r, Authentication authentication) {
        carregarAutorizada(r.contaOrigem(), authentication);
        UUID id = useCase.transferir(new TransferirCommand(
                r.contaOrigem(), r.contaDestino(), r.valor(), r.descricao()));
        return new TransferenciaResponse(id, r.contaOrigem(), r.contaDestino(), r.valor());
    }

    @GetMapping("/{numero}/extrato")
    public List<TransacaoResponse> extrato(
            @PathVariable long numero,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fim,
            @RequestParam(required = false) TipoTransacao tipo,
            Authentication authentication) {
        carregarAutorizada(numero, authentication);
        return useCase.consultarExtrato(numero, inicio, fim, tipo).stream()
                .map(TransacaoResponse::from).toList();
    }

    @PostMapping("/{numero}/taxa-manutencao")
    public ContaResponse taxaManutencao(@PathVariable long numero) {
        return ContaResponse.from(useCase.aplicarTaxaManutencao(numero));
    }

    @PostMapping("/{numero}/rendimento")
    public RendimentoResponse rendimento(@PathVariable long numero) {
        return new RendimentoResponse(numero, useCase.aplicarRendimento(numero).valor());
    }

    @DeleteMapping("/{numero}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void encerrar(@PathVariable long numero) {
        useCase.encerrarConta(numero);
    }

    private Conta carregarAutorizada(long numero, Authentication authentication) {
        Conta conta = useCase.buscarPorNumero(numero);
        auth.exigirAcessoAoTitular(authentication, conta.getClienteId());
        return conta;
    }
}
