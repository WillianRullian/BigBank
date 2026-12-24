package com.bigbank.application.port;

import com.bigbank.application.dto.ResumoGestorDto;
import com.bigbank.domain.model.conta.Transacao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * Porta de consultas agregadas otimizadas para os painéis do cliente e do gestor.
 */
public interface DashboardQueryPort {

    ResumoGestorDto consultarResumoGestor(Instant desde);

    List<Transacao> listarUltimasTransacoesCliente(Collection<Long> numerosConta, int limite);
}
