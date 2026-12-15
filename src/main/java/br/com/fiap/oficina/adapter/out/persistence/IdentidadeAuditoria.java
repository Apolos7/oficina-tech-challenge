package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.auditoria.IdentificadorUsuarioAutenticado;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

final class IdentidadeAuditoria {
    private IdentidadeAuditoria() { }

    static String usuarioAtual() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null || !autenticacao.isAuthenticated()
                || autenticacao instanceof AnonymousAuthenticationToken
                || !(autenticacao.getPrincipal() instanceof IdentificadorUsuarioAutenticado principal)) {
            return null;
        }
        String id = principal.idUsuario();
        return id == null || id.isBlank() ? null : id;
    }
}
