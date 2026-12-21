package br.com.fiap.oficina.adapter.out.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class ContaAutenticada implements UserDetails {
    private final String nomeUsuario;
    private final String hashSenha;
    private final boolean ativa;
    private final List<String> papeis;
    private final List<String> escopos;

    private ContaAutenticada(String nomeUsuario, String hashSenha, boolean ativa,
                             List<String> papeis, List<String> escopos) {
        this.nomeUsuario = nomeUsuario;
        this.hashSenha = hashSenha;
        this.ativa = ativa;
        this.papeis = List.copyOf(papeis);
        this.escopos = List.copyOf(escopos);
    }

    public static ContaAutenticada criar(String nomeUsuario, String hashSenha, boolean ativa,
                                         List<String> papeis, List<String> escopos) {
        return new ContaAutenticada(nomeUsuario, hashSenha, ativa, papeis, escopos);
    }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> autoridades = new ArrayList<>(escopos.stream().map(SimpleGrantedAuthority::new).toList());
        papeis.stream().map(papel -> new SimpleGrantedAuthority("ROLE_" + papel)).forEach(autoridades::add);
        return List.copyOf(autoridades);
    }
    @Override public String getPassword() { return hashSenha; }
    @Override public String getUsername() { return nomeUsuario; }
    @Override public boolean isEnabled() { return ativa; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
}
