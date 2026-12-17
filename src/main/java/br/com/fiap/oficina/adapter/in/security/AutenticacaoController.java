package br.com.fiap.oficina.adapter.in.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public final class AutenticacaoController {
    private final AuthenticationManager authenticationManager;
    private final TokenIssuer tokenIssuer;

    public AutenticacaoController(AuthenticationManager authenticationManager, TokenIssuer tokenIssuer) {
        this.authenticationManager = authenticationManager;
        this.tokenIssuer = tokenIssuer;
    }

    @PostMapping("/login")
    public TokenIssuer.DadosToken login(@Valid @RequestBody RequisicaoLogin requisicao) {
        try {
            Authentication autenticacao = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(requisicao.username(), requisicao.password()));
            return tokenIssuer.emitir(autenticacao);
        } catch (AuthenticationException erro) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas");
        }
    }

    public record RequisicaoLogin(@NotBlank String username, @NotBlank String password) { }
}
