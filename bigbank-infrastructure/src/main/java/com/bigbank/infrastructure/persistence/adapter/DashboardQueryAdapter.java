package com.bigbank.infrastructure.persistence.adapter;

import com.bigbank.application.dto.ResumoGestorDto;
import com.bigbank.application.dto.ResumoGestorDto.ResumoContasPorTipo;
import com.bigbank.application.dto.ResumoGestorDto.ResumoProdutosPorTipo;
import com.bigbank.application.port.DashboardQueryPort;
import com.bigbank.domain.model.conta.TipoConta;
import com.bigbank.domain.model.conta.Transacao;
import com.bigbank.domain.model.produto.TipoProduto;
import com.bigbank.infrastructure.persistence.jpa.entity.TransacaoJpaEntity;
import com.bigbank.infrastructure.persistence.jpa.repository.ClienteSpringDataRepository;
import com.bigbank.infrastructure.persistence.jpa.repository.ContaSpringDataRepository;
import com.bigbank.infrastructure.persistence.jpa.repository.ProdutoBancarioSpringDataRepository;
import com.bigbank.infrastructure.persistence.jpa.repository.TransacaoSpringDataRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * Adaptador de consultas agregadas para os painéis gerencial e do cliente.
 * <p>
 * Os indicadores {@code transacoesUltimas24h} e {@code volumeUltimas24h} contabilizam lançamentos
 * brutos no livro-razão entre contas (incluindo ambas as pontas de transferências internas).
 */
@Component
public class DashboardQueryAdapter implements DashboardQueryPort {

    private static final int ESCALA_MONETARIA = 2;
    private static final int LIMITE_QUERY_TOP_5 = 5;
    private static final int LIMITE_MAXIMO_TRANSACOES = 100;
    private static final Sort ORDENACAO_RECENTES = Sort.by(Sort.Direction.DESC, "ocorridaEm")
            .and(Sort.by(Sort.Direction.DESC, "id"));

    private final ClienteSpringDataRepository clienteRepository;
    private final ContaSpringDataRepository contaRepository;
    private final ProdutoBancarioSpringDataRepository produtoRepository;
    private final TransacaoSpringDataRepository transacaoRepository;

    public DashboardQueryAdapter(
            ClienteSpringDataRepository clienteRepository,
            ContaSpringDataRepository contaRepository,
            ProdutoBancarioSpringDataRepository produtoRepository,
            TransacaoSpringDataRepository transacaoRepository
    ) {
        this.clienteRepository = clienteRepository;
        this.contaRepository = contaRepository;
        this.produtoRepository = produtoRepository;
        this.transacaoRepository = transacaoRepository;
    }

    @Override
    public ResumoGestorDto consultarResumoGestor(Instant desde) {
        long totalClientesAtivos = clienteRepository.countByAtivoTrue();

        List<ResumoContasPorTipo> contasPorTipo = contaRepository.resumirAtivasPorTipo().stream()
                .map(row -> new ResumoContasPorTipo(
                        (TipoConta) row[0],
                        ((Number) row[1]).longValue(),
                        escalar((BigDecimal) row[2])
                ))
                .toList();
        long totalContasAtivas = contasPorTipo.stream()
                .mapToLong(ResumoContasPorTipo::quantidade)
                .sum();
        BigDecimal saldoTotalSobCustodia = escalar(contasPorTipo.stream()
                .map(ResumoContasPorTipo::saldoTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        List<ResumoProdutosPorTipo> produtosPorTipo = produtoRepository.contarAtivosPorTipo().stream()
                .map(row -> new ResumoProdutosPorTipo(
                        (TipoProduto) row[0],
                        ((Number) row[1]).longValue()
                ))
                .toList();
        long totalProdutosAtivos = produtosPorTipo.stream()
                .mapToLong(ResumoProdutosPorTipo::quantidade)
                .sum();

        List<Object[]> resumoTransacoes = transacaoRepository.resumirDesde(desde);
        Object[] rowTransacoes = resumoTransacoes.isEmpty()
                ? new Object[]{0L, BigDecimal.ZERO}
                : resumoTransacoes.getFirst();
        long transacoesUltimas24h = ((Number) rowTransacoes[0]).longValue();
        BigDecimal volumeUltimas24h = escalar((BigDecimal) rowTransacoes[1]);

        return new ResumoGestorDto(
                totalClientesAtivos,
                totalContasAtivas,
                saldoTotalSobCustodia,
                contasPorTipo,
                totalProdutosAtivos,
                produtosPorTipo,
                transacoesUltimas24h,
                volumeUltimas24h
        );
    }

    @Override
    public List<Transacao> listarUltimasTransacoesCliente(Collection<Long> numerosConta, int limite) {
        if (numerosConta == null || numerosConta.isEmpty() || limite <= 0) {
            return List.of();
        }
        int limiteSeguro = Math.min(limite, LIMITE_MAXIMO_TRANSACOES);
        if (limiteSeguro <= LIMITE_QUERY_TOP_5) {
            return transacaoRepository.findTop5ByNumeroContaInOrderByOcorridaEmDescIdDesc(numerosConta).stream()
                    .limit(limiteSeguro)
                    .map(TransacaoRepositoryAdapter::toDomain)
                    .toList();
        }
        Specification<TransacaoJpaEntity> spec = (root, _, _) -> root.get("numeroConta").in(numerosConta);
        Pageable pageable = PageRequest.of(0, limiteSeguro, ORDENACAO_RECENTES);
        return transacaoRepository.findAll(spec, pageable).stream()
                .map(TransacaoRepositoryAdapter::toDomain)
                .toList();
    }

    private static BigDecimal escalar(BigDecimal valor) {
        BigDecimal base = valor != null ? valor : BigDecimal.ZERO;
        return base.setScale(ESCALA_MONETARIA, RoundingMode.HALF_EVEN);
    }
}
