package br.com.fiap.oficina.application.cliente;

public class DocumentoJaCadastradoException extends IllegalArgumentException {
    public DocumentoJaCadastradoException() {
        super("CPF ou CNPJ já cadastrado");
    }
}
