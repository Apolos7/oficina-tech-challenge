package br.com.fiap.oficina.application.auditoria;

public class AcessoHistoricoNegadoException extends RuntimeException {
    public AcessoHistoricoNegadoException() {
        super("Usuário não autorizado a consultar o histórico de auditoria");
    }
}
