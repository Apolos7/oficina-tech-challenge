package br.com.fiap.oficina.adapter.in.security;

import br.com.fiap.oficina.application.port.in.GestaoContas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
    private final GestaoContas gestaoContas;

    public AutenticacaoController(AuthenticationManager gerenciadorAutenticacao, EmissorDeToken emissorDeToken,
                                  GestaoContas gestaoContas) {
        this.gerenciadorAutenticacao = gerenciadorAutenticacao;
        this.emissorDeToken = emissorDeToken;
        this.gestaoContas = gestaoContas;
    }

    @Operation(summary = "Autenticar Conta", responses = {
            @ApiResponse(responseCode = "200", description = "Token emitido; indica se a senha inicial precisa ser trocada"),
            @ApiResponse(responseCode = "401", description = "Credenciais inválidas")
    })
    @PostMapping("/login")
    public EmissorDeToken.DadosToken login(@Valid @RequestBody RequisicaoLogin requisicao) {
        try {
            Authentication autenticacao = gerenciadorAutenticacao.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(requisicao.nomeUsuario(), requisicao.senha()));
            return emissorDeToken.emitir(autenticacao, gestaoContas.senhaInicialPendente(autenticacao.getName()));
        } catch (AuthenticationException erro) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas");
        }
    }

    public record RequisicaoLogin(@NotBlank String nomeUsuario, @NotBlank String senha) { }
}
