package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.auditoria.AcessoHistoricoNegadoException;
import br.com.fiap.oficina.application.auditoria.PoliticaAcessoHistorico;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public class PoliticaAcessoHistoricoSpringSecurity implements PoliticaAcessoHistorico {
    public static final String AUTORIDADE_CONSULTA = "AUDITORIA_CONSULTAR";

    @Override
    public void exigirConsultaAutorizada() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        boolean autorizado = autenticacao != null && autenticacao.isAuthenticated()
                && !(autenticacao instanceof AnonymousAuthenticationToken)
                && autenticacao.getAuthorities().stream()
                .anyMatch(autoridade -> AUTORIDADE_CONSULTA.equals(autoridade.getAuthority()));
        if (!autorizado) throw new AcessoHistoricoNegadoException();
    }
}
