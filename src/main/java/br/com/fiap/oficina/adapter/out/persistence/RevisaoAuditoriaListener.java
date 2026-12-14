package br.com.fiap.oficina.adapter.out.persistence;

import org.hibernate.envers.RevisionListener;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import br.com.fiap.oficina.application.auditoria.IdentificadorUsuarioAutenticado;

class RevisaoAuditoriaListener implements RevisionListener {
    @Override
    public void newRevision(Object revisionEntity) {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.isAuthenticated()
                && !(autenticacao instanceof AnonymousAuthenticationToken)
                && autenticacao.getPrincipal() instanceof IdentificadorUsuarioAutenticado principal
                && principal.idUsuario() != null && !principal.idUsuario().isBlank()) {
            ((RevisaoAuditoria) revisionEntity).actorId = principal.idUsuario();
        }
    }
}
