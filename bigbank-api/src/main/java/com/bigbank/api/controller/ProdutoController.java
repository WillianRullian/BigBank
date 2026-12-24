package com.bigbank.api.controller;

import com.bigbank.api.dto.PaginaResponse;
import com.bigbank.api.dto.ProdutoDtos.AlterarLimiteRequest;
import com.bigbank.api.dto.ProdutoDtos.ContratarCartaoRequest;
import com.bigbank.api.dto.ProdutoDtos.ContratarEmprestimoRequest;
import com.bigbank.api.dto.ProdutoDtos.ContratarInvestimentoRequest;
import com.bigbank.api.dto.ProdutoDtos.ContratarSeguroRequest;
import com.bigbank.api.dto.ProdutoDtos.PagarFaturaRequest;
import com.bigbank.api.dto.ProdutoDtos.ProdutoResponse;
import com.bigbank.api.dto.ProdutoDtos.ProjecaoInvestimentoResponse;
import com.bigbank.api.dto.ProdutoDtos.SimularEmprestimoRequest;
import com.bigbank.api.dto.ProdutoDtos.ValorCartaoRequest;
import com.bigbank.api.security.AutenticacaoHelper;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.dto.SimulacaoEmprestimoDto;
import com.bigbank.application.usecase.GerenciarProdutoUseCase;
import com.bigbank.domain.model.produto.ProdutoBancario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/produtos")
public class ProdutoController {

    private final GerenciarProdutoUseCase useCase;
    private final AutenticacaoHelper auth;

    public ProdutoController(GerenciarProdutoUseCase useCase, AutenticacaoHelper auth) {
        this.useCase = useCase;
        this.auth = auth;
    }

    @PostMapping("/cartoes")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoResponse contratarCartao(@Valid @RequestBody ContratarCartaoRequest r) {
        return ProdutoResponse.from(useCase.contratarCartao(r.clienteId(), r.validade(), r.limiteTotal()));
    }

    @PostMapping("/cartoes/{id}/compras")
    public ProdutoResponse comprar(
            @PathVariable UUID id, @Valid @RequestBody ValorCartaoRequest r, Authentication authentication) {
        return ProdutoResponse.from(
                useCase.realizarCompraCartao(id, r.valor(), auth.extrairAtor(authentication)));
    }

    @PostMapping("/cartoes/{id}/pagamentos")
    public ProdutoResponse pagarFatura(
            @PathVariable UUID id, @Valid @RequestBody PagarFaturaRequest r, Authentication authentication) {
        return ProdutoResponse.from(
                useCase.pagarFaturaCartao(id, r.numeroContaPagamento(), r.valor(), auth.extrairAtor(authentication)));
    }

    @PatchMapping("/cartoes/{id}/limite")
    public ProdutoResponse alterarLimite(@PathVariable UUID id, @Valid @RequestBody AlterarLimiteRequest r) {
        return ProdutoResponse.from(useCase.alterarLimiteCartao(id, r.novoLimite()));
    }

    @PostMapping("/emprestimos")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoResponse contratarEmprestimo(@Valid @RequestBody ContratarEmprestimoRequest r) {
        return ProdutoResponse.from(useCase.contratarEmprestimo(
                r.clienteId(), r.valorPrincipal(), r.taxaJurosMensalPercentual(), r.parcelas()));
    }

    @PostMapping("/emprestimos/simulacao")
    public SimulacaoEmprestimoDto simular(@Valid @RequestBody SimularEmprestimoRequest r) {
        return useCase.simularEmprestimo(r.valorPrincipal(), r.taxaJurosMensalPercentual(), r.parcelas());
    }

    @PostMapping("/emprestimos/{id}/parcelas")
    public ProdutoResponse pagarParcela(@PathVariable UUID id, Authentication authentication) {
        return ProdutoResponse.from(useCase.pagarParcelaEmprestimo(id, auth.extrairAtor(authentication)));
    }

    @PostMapping("/investimentos")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoResponse contratarInvestimento(@Valid @RequestBody ContratarInvestimentoRequest r) {
        return ProdutoResponse.from(useCase.contratarInvestimento(
                r.clienteId(), r.nomeAtivo(), r.valorInicial(), r.rendimentoMensalPercentual()));
    }

    @GetMapping("/investimentos/{id}/projecao")
    public ProjecaoInvestimentoResponse projetar(
            @PathVariable UUID id,
            @RequestParam @Min(0) @Max(1200) int meses,
            Authentication authentication) {
        return new ProjecaoInvestimentoResponse(
                id, meses, useCase.projetarInvestimento(id, meses, auth.extrairAtor(authentication)).valor());
    }

    @PostMapping("/seguros")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoResponse contratarSeguro(@Valid @RequestBody ContratarSeguroRequest r) {
        return ProdutoResponse.from(useCase.contratarSeguro(
                r.clienteId(), r.tipoSeguro(), r.valorMensal(), r.cobertura()));
    }

    @GetMapping
    public PaginaResponse<ProdutoResponse> listarTodos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PaginaResponse.from(
                useCase.listarTodosPaginado(Paginacao.of(page, size)),
                ProdutoResponse::from
        );
    }

    @GetMapping("/cliente/{clienteId}")
    public List<ProdutoResponse> listarPorCliente(@PathVariable UUID clienteId, Authentication authentication) {
        auth.exigirAcessoAoTitular(authentication, clienteId);
        return useCase.listarPorCliente(clienteId).stream().map(ProdutoResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ProdutoResponse buscar(@PathVariable UUID id, Authentication authentication) {
        return ProdutoResponse.from(carregarAutorizado(id, authentication));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelar(@PathVariable UUID id) {
        useCase.cancelarProduto(id);
    }

    private ProdutoBancario carregarAutorizado(UUID id, Authentication authentication) {
        ProdutoBancario p = useCase.buscarPorId(id);
        auth.exigirAcessoAoTitular(authentication, p.getClienteId());
        return p;
    }
}
