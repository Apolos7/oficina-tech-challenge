package br.com.fiap.oficina.adapter.in.security;

import br.com.fiap.oficina.adapter.in.http.ErroApi;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contas/senha")
public class TrocaSenhaController {
    private final GestaoContas gestaoContas;
    private final UserDetailsService servicoDeContas;
    private final EmissorDeToken emissorDeToken;

    public TrocaSenhaController(GestaoContas gestaoContas, UserDetailsService servicoDeContas,
                                EmissorDeToken emissorDeToken) {
        this.gestaoContas = gestaoContas;
        this.servicoDeContas = servicoDeContas;
        this.emissorDeToken = emissorDeToken;
    }

    @Operation(summary = "Alterar a própria senha", responses = {
            @ApiResponse(responseCode = "200", description = "Senha alterada; retorna um token com as permissões atualizadas"),
            @ApiResponse(responseCode = "400", description = "Senha inválida", content = @Content(schema = @Schema(implementation = ErroApi.class))),
            @ApiResponse(responseCode = "403", description = "Token sem permissão para alterar a senha"),
            @ApiResponse(responseCode = "409", description = "Conta alterada durante a operação", content = @Content(schema = @Schema(implementation = ErroApi.class)))
    })
    @Secured("conta:alterar-propria-senha")
    @PutMapping
    public ResponseEntity<EmissorDeToken.DadosToken> alterar(@Valid @RequestBody RequisicaoTrocaSenha requisicao,
                                                             Authentication autenticacao) {
        gestaoContas.alterarPropriaSenha(autenticacao.getName(), requisicao.senhaNova());
        var conta = servicoDeContas.loadUserByUsername(autenticacao.getName());
        var autenticacaoAtualizada = UsernamePasswordAuthenticationToken.authenticated(
                conta, null, conta.getAuthorities());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(emissorDeToken.emitir(autenticacaoAtualizada, false));
    }

    public record RequisicaoTrocaSenha(@NotBlank @Size(min = 12) String senhaNova) { }
}
