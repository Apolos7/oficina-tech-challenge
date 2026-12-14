package br.com.fiap.oficina.application.auditoria;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class ConsultaHistoricoAuditoria implements ConsultarHistoricoAuditoria {
    private final LeitorHistoricoAuditoria leitor;
    private final PoliticaAcessoHistorico politicaAcesso;

    public ConsultaHistoricoAuditoria(LeitorHistoricoAuditoria leitor, PoliticaAcessoHistorico politicaAcesso) {
        this.leitor = leitor;
        this.politicaAcesso = politicaAcesso;
    }

    @Override
    public List<EventoHistoricoAuditoria> consultar(TipoRegistroAuditoria tipoRegistro, UUID registroId) {
        Objects.requireNonNull(tipoRegistro, "Tipo de registro é obrigatório");
        Objects.requireNonNull(registroId, "Identificador do registro é obrigatório");
        politicaAcesso.exigirConsultaAutorizada();
        return leitor.consultar(tipoRegistro, registroId);
    }
}
