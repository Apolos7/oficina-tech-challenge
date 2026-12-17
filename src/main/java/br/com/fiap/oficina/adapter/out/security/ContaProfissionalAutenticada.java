package br.com.fiap.oficina.adapter.out.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class ContaProfissionalAutenticada implements UserDetails {
    private final String username;
    private final String passwordHash;
    private final boolean active;
    private final List<String> roles;
    private final List<String> scopes;

    private ContaProfissionalAutenticada(String username, String passwordHash, boolean active,
                                         List<String> roles, List<String> scopes) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.active = active;
        this.roles = List.copyOf(roles);
        this.scopes = List.copyOf(scopes);
    }

    public static ContaProfissionalAutenticada criar(String username, String passwordHash, boolean active,
                                                     List<String> roles, List<String> scopes) {
        return new ContaProfissionalAutenticada(username, passwordHash, active, roles, scopes);
    }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>(scopes.stream().map(SimpleGrantedAuthority::new).toList());
        roles.stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role)).forEach(authorities::add);
        return List.copyOf(authorities);
    }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return username; }
    @Override public boolean isEnabled() { return active; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
}
