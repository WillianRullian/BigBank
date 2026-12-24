package com.bigbank.application.port;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.domain.model.conta.TipoTransacao;
import com.bigbank.domain.model.conta.Transacao;

import java.time.Instant;
import java.util.List;

public interface TransacaoRepository {

    List<Transacao> listarPorConta(long numeroConta, Instant inicio, Instant fim, TipoTransacao tipo);

    Pagina<Transacao> listarPorContaPaginado(
            long numeroConta,
            Instant inicio,
            Instant fim,
            TipoTransacao tipo,
            Paginacao paginacao
    );
}
