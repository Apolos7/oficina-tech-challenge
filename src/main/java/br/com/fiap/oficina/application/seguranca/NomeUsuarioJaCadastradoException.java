package br.com.fiap.oficina.application.seguranca;

public class NomeUsuarioJaCadastradoException extends IllegalArgumentException {
    public NomeUsuarioJaCadastradoException() {
        super("Nome de usuário já cadastrado");
    }
}
