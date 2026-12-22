package br.com.fiap.oficina.adapter.in.notificacao;

import br.com.fiap.oficina.application.notificacao.EventoNotificacaoDaOS;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.security.Principal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/notificacoes")
public class NotificacoesSseController {
    private final GestaoContas contas;
    private final GerenciadorDeNotificacoesSse notificacoes;

    public NotificacoesSseController(GestaoContas contas, GerenciadorDeNotificacoesSse notificacoes) {
        this.contas = contas;
        this.notificacoes = notificacoes;
    }

    @Operation(summary = "Acompanhar notificações das ordens de serviço", description = "Fluxo SSE autenticado com o escopo notificacao:acompanhar. A conexão é vinculada ao cliente da conta autenticada e entrega somente eventos novos; a reconexão não repete eventos anteriores.", responses = {
            @ApiResponse(responseCode = "200", description = "Fluxo SSE de notificações", content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(implementation = EventoNotificacaoDaOS.class))),
            @ApiResponse(responseCode = "404", description = "Conta sem cliente vinculado")
    })
    @Secured("notificacao:acompanhar")
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter acompanhar(Principal autenticacao) {
        UUID clienteId = contas.clienteIdVinculado(autenticacao.getName())
                .orElseThrow(ClienteDaContaNaoEncontradoException::new);
        return notificacoes.inscrever(clienteId);
    }

    @ExceptionHandler(ClienteDaContaNaoEncontradoException.class)
    ResponseEntity<Void> clienteNaoEncontrado() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
}
