package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.ordemservico.DadosPedidoDeCompra;
import br.com.fiap.oficina.application.ordemservico.DadosPendenciaEstoque;
import br.com.fiap.oficina.application.port.in.GestaoPedidosDeCompra;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class PedidosCompraController {
    private final GestaoPedidosDeCompra compras;
    public PedidosCompraController(GestaoPedidosDeCompra compras) { this.compras = compras; }

    @Operation(summary = "Consultar pendências do item de estoque", responses = {@ApiResponse(responseCode = "200", description = "Pendências encontradas"), @ApiResponse(responseCode = "404", description = "Item de estoque não encontrado")})
    @Secured("pedido-compra:consultar")
    @GetMapping("/estoque/{itemId}/pendencias")
    public ResponseEntity<List<DadosPendenciaEstoque>> pendencias(@PathVariable UUID itemId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(compras.consultarPendencias(itemId));
    }
    @Operation(summary = "Gerar pedido integral de compra", responses = {@ApiResponse(responseCode = "201", description = "Pedido gerado"), @ApiResponse(responseCode = "404", description = "Item não encontrado"), @ApiResponse(responseCode = "409", description = "Operação inválida")})
    @Secured("pedido-compra:gerar")
    @PostMapping("/pedidos-compra")
    public ResponseEntity<DadosPedidoDeCompra> gerar(@RequestBody GeracaoPedido requisicao, UriComponentsBuilder uri) {
        if (requisicao.itemDoServicoId() == null) throw new IllegalArgumentException("Item do serviço é obrigatório");
        DadosPedidoDeCompra pedido = compras.gerar(requisicao.itemDoServicoId());
        return ResponseEntity.created(uri.path("/api/pedidos-compra/{id}").buildAndExpand(pedido.id()).toUri()).cacheControl(CacheControl.noStore()).body(pedido);
    }
    @Operation(summary = "Consultar pedido de compra", responses = {@ApiResponse(responseCode = "200", description = "Pedido encontrado"), @ApiResponse(responseCode = "404", description = "Pedido não encontrado")})
    @Secured("pedido-compra:consultar")
    @GetMapping("/pedidos-compra/{id}")
    public ResponseEntity<DadosPedidoDeCompra> consultar(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(compras.consultarPedido(id));
    }
    @Operation(summary = "Registrar recebimento integral", responses = {@ApiResponse(responseCode = "200", description = "Pedido recebido"), @ApiResponse(responseCode = "404", description = "Pedido não encontrado"), @ApiResponse(responseCode = "409", description = "Operação inválida")})
    @Secured("pedido-compra:registrar-recebimento")
    @PostMapping("/pedidos-compra/{id}/recebimento")
    public ResponseEntity<DadosPedidoDeCompra> receber(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(compras.registrarRecebimento(id));
    }
    public record GeracaoPedido(UUID itemDoServicoId) { }
}
