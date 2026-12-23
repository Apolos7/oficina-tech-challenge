package br.com.fiap.oficina.adapter.out.security;

import br.com.fiap.oficina.application.port.out.CodificadorDeSenha;
import org.springframework.security.crypto.password.PasswordEncoder;

public final class CodificadorDeSenhaBCrypt implements CodificadorDeSenha {
    private final PasswordEncoder codificador;

    public CodificadorDeSenhaBCrypt(PasswordEncoder codificador) { this.codificador = codificador; }

    @Override public String codificar(String senha) { return codificador.encode(senha); }
    @Override public boolean corresponde(String senha, String hash) { return codificador.matches(senha, hash); }
}
