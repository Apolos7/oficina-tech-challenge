package br.com.fiap.oficina.application.auditoria;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record EventoHistoricoAuditoria(
        int revisao,
        Instant instante,
        UUID registroId,
        TipoRegistroAuditoria tipoRegistro,
        TipoOperacaoAuditoria operacao,
        String usuarioId,
        Map<String, AlteracaoCampoAuditoria> alteracoes) {
    public EventoHistoricoAuditoria {
        alteracoes = Map.copyOf(alteracoes);
    }
}
