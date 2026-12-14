package br.com.fiap.oficina.application.auditoria;

import java.util.List;
import java.util.UUID;

public interface ConsultarHistoricoAuditoria {
    List<EventoHistoricoAuditoria> consultar(TipoRegistroAuditoria tipoRegistro, UUID registroId);
}
