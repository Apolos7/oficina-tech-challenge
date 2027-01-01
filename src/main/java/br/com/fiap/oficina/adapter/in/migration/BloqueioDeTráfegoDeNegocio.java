package br.com.fiap.oficina.adapter.in.migration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

@Component
public class BloqueioDeTráfegoDeNegocio implements HandlerInterceptor {
    private final CoordenadorMigracoes coordenador;

    public BloqueioDeTráfegoDeNegocio(CoordenadorMigracoes coordenador) { this.coordenador = coordenador; }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (coordenador.pronto()) return true;
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType("application/problem+json");
        response.getWriter().write("{\"title\":\"Aplicação indisponível\",\"detail\":\"As migrations ainda não foram validadas.\"}");
        return false;
    }
}
