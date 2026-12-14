package br.com.fiap.oficina.application.auditoria;

public class HistoricoAindaIndisponivelException extends RuntimeException {
    public HistoricoAindaIndisponivelException() {
        super("A persistência de ordens de serviço ainda não foi integrada ao histórico de auditoria");
    }
}
