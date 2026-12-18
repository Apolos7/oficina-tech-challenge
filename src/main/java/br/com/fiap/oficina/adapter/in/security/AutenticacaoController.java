package br.com.fiap.oficina.adapter.in.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
@RequestMapping("/api/autenticacao")
public final class AutenticacaoController {
    private final AuthenticationManager gerenciadorAutenticacao;
    private final EmissorDeToken emissorDeToken;

    public AutenticacaoController(AuthenticationManager gerenciadorAutenticacao, EmissorDeToken emissorDeToken) {
        this.gerenciadorAutenticacao = gerenciadorAutenticacao;
        this.emissorDeToken = emissorDeToken;
    }

    @PostMapping("/login")
    public EmissorDeToken.DadosToken login(@Valid @RequestBody RequisicaoLogin requisicao) {
        try {
            Authentication autenticacao = gerenciadorAutenticacao.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(requisicao.nomeUsuario(), requisicao.senha()));
            return emissorDeToken.emitir(autenticacao);
        } catch (AuthenticationException erro) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas");
        }
    }

    public record RequisicaoLogin(@NotBlank String nomeUsuario, @NotBlank String senha) { }
}
