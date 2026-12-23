package br.com.fiap.oficina.application.cliente;

public final class CadastroVinculadoException extends RuntimeException {
    public CadastroVinculadoException() { super("Cadastro possui vínculos que impedem a exclusão"); }
}
