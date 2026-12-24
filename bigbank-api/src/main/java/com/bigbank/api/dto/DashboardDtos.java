package com.bigbank.api.dto;

import com.bigbank.api.dto.ClienteDtos.ClienteResponse;
import com.bigbank.api.dto.ContaDtos.ContaResponse;
import com.bigbank.api.dto.ContaDtos.TransacaoResponse;
import com.bigbank.api.dto.ProdutoDtos.ProdutoResponse;
import com.bigbank.application.dto.ResumoClienteDto;
import com.bigbank.application.dto.ResumoGestorDto;
import com.bigbank.application.dto.ResumoGestorDto.ResumoContasPorTipo;
import com.bigbank.application.dto.ResumoGestorDto.ResumoProdutosPorTipo;
import com.bigbank.domain.model.conta.TipoConta;
import com.bigbank.domain.model.produto.TipoProduto;

import java.math.BigDecimal;
import java.util.List;

public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record DashboardClienteResponse(
            ClienteResponse cliente,
            BigDecimal saldoTotalContas,
            int quantidadeContasAtivas,
            BigDecimal faturaTotalCartoes,
            BigDecimal limiteDisponivelTotalCartoes,
            int quantidadeProdutosAtivos,
            List<ContaResponse> contas,
            List<ProdutoResponse> produtos,
            List<TransacaoResponse> ultimasTransacoes
    ) {
        public static DashboardClienteResponse from(ResumoClienteDto dto) {
            return new DashboardClienteResponse(
                    ClienteResponse.from(dto.cliente()),
                    dto.saldoTotalContas(),
                    dto.quantidadeContasAtivas(),
                    dto.faturaTotalCartoes(),
                    dto.limiteDisponivelTotalCartoes(),
                    dto.quantidadeProdutosAtivos(),
                    dto.contas().stream().map(ContaResponse::from).toList(),
                    dto.produtos().stream().map(ProdutoResponse::from).toList(),
                    dto.ultimasTransacoes().stream().map(TransacaoResponse::from).toList()
            );
        }
    }

    public record ContasPorTipoResponse(
            TipoConta tipo,
            long quantidade,
            BigDecimal saldoTotal
    ) {
        public static ContasPorTipoResponse from(ResumoContasPorTipo resumo) {
            return new ContasPorTipoResponse(resumo.tipo(), resumo.quantidade(), resumo.saldoTotal());
        }
    }

    public record ProdutosPorTipoResponse(
            TipoProduto tipo,
            long quantidade
    ) {
        public static ProdutosPorTipoResponse from(ResumoProdutosPorTipo resumo) {
            return new ProdutosPorTipoResponse(resumo.tipo(), resumo.quantidade());
        }
    }

    public record DashboardGestorResponse(
            long totalClientesAtivos,
            long totalContasAtivas,
            BigDecimal saldoTotalSobCustodia,
            List<ContasPorTipoResponse> contasPorTipo,
            long totalProdutosAtivos,
            List<ProdutosPorTipoResponse> produtosPorTipo,
            long transacoesUltimas24h,
            BigDecimal volumeUltimas24h
    ) {
        public static DashboardGestorResponse from(ResumoGestorDto dto) {
            return new DashboardGestorResponse(
                    dto.totalClientesAtivos(),
                    dto.totalContasAtivas(),
                    dto.saldoTotalSobCustodia(),
                    dto.contasPorTipo().stream().map(ContasPorTipoResponse::from).toList(),
                    dto.totalProdutosAtivos(),
                    dto.produtosPorTipo().stream().map(ProdutosPorTipoResponse::from).toList(),
                    dto.transacoesUltimas24h(),
                    dto.volumeUltimas24h()
            );
        }
    }
}
