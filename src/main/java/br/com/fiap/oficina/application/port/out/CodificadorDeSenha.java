package br.com.fiap.oficina.application.port.out;

public interface CodificadorDeSenha {
    String codificar(String senha);
    boolean corresponde(String senha, String hash);
}
