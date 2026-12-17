package br.com.fiap.oficina.adapter.out.security;

import br.com.fiap.oficina.application.port.out.CodificadorDeSenha;
import org.springframework.security.crypto.password.PasswordEncoder;

public final class CodificadorDeSenhaBCrypt implements CodificadorDeSenha {
    private final PasswordEncoder encoder;

    public CodificadorDeSenhaBCrypt(PasswordEncoder encoder) { this.encoder = encoder; }

    @Override public String codificar(String senha) { return encoder.encode(senha); }
}
