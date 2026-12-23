package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.ordemservico.DadosItemDoServico;
import br.com.fiap.oficina.application.ordemservico.DadosOrcamentoDaOS;
import br.com.fiap.oficina.application.ordemservico.DadosServicoDaOS;
import br.com.fiap.oficina.application.port.in.ConsultaOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.security.Principal;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Dados ou identificador inválidos", content = @Content(schema = @Schema(implementation = ErroApi.class))),
        @ApiResponse(responseCode = "404", description = "Ordem não encontrada ou não vinculada ao cliente autenticado", content = @Content(schema = @Schema(implementation = ErroApi.class))),
        @ApiResponse(responseCode = "409", description = "Operação inválida para o estado da ordem", content = @Content(schema = @Schema(implementation = ErroApi.class)))
})
@RequestMapping("/api/ordens-servico")
public class OrdensServicoController {
    private final GestaoOrdensDeServico ordens;
    private final GestaoItensDaOrdemDeServico itens;
    private final ConsultaOrdensDeServico consulta;
    private final GestaoContas contas;
    public OrdensServicoController(GestaoOrdensDeServico ordens, GestaoItensDaOrdemDeServico itens,
            ConsultaOrdensDeServico consulta, GestaoContas contas) {
        this.ordens = ordens;
        this.itens = itens;
        this.consulta = consulta;
        this.contas = contas;
    }

    @Operation(summary = "Receber ordem de serviço", responses = @ApiResponse(responseCode = "201", description = "Criado"))
    @Secured("ordem:receber")
    @PostMapping
    public ResponseEntity<OrdemCriada> receber(@RequestBody Recebimento r) {
        if (r.clienteId() == null || r.veiculoId() == null || r.servicosSolicitados() == null || r.servicosSolicitados().contains(null)) throw new IllegalArgumentException("Cliente, veículo e serviços são obrigatórios");
        UUID id = ordens.receber(r.clienteId(), r.veiculoId(), r.servicosSolicitados());
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(new OrdemCriada(id));
    }
    @Operation(summary = "Adicionar serviço solicitado", responses = @ApiResponse(responseCode = "201", description = "Criado"))
    @Secured("ordem:receber")
    @PostMapping("/{ordemId}/servicos")
    public ResponseEntity<DadosServicoDaOS> adicionarServico(@PathVariable UUID ordemId, @RequestBody Servico r) {
        validarServico(r);
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(ordens.adicionarServicoSolicitado(ordemId, r.servicoId()));
    }
    @Operation(summary = "Iniciar diagnóstico", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:diagnosticar")
    @PostMapping("/{ordemId}/diagnostico")
    public ResponseEntity<Void> diagnostico(@PathVariable UUID ordemId) { ordens.iniciarDiagnostico(ordemId); return concluido(); }
    @Operation(summary = "Iniciar diagnóstico adicional", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:diagnosticar")
    @PostMapping("/{ordemId}/diagnostico-adicional")
    public ResponseEntity<Void> diagnosticoAdicional(@PathVariable UUID ordemId) { ordens.iniciarDiagnosticoAdicional(ordemId); return concluido(); }
    @Operation(summary = "Adicionar serviço adicional", responses = @ApiResponse(responseCode = "201", description = "Criado"))
    @Secured("ordem:diagnosticar")
    @PostMapping("/{ordemId}/servicos-adicionais")
    public ResponseEntity<DadosServicoDaOS> adicional(@PathVariable UUID ordemId, @RequestBody Servico r) {
        validarServico(r);
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(ordens.adicionarServicoAdicional(ordemId, r.servicoId()));
    }
    @Operation(summary = "Enviar orçamento", responses = @ApiResponse(responseCode = "200", description = "Orçamento enviado"))
    @Secured("ordem:diagnosticar")
    @PostMapping("/{ordemId}/orcamento")
    public ResponseEntity<DadosOrcamentoDaOS> orcamento(@PathVariable UUID ordemId) { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ordens.enviarOrcamento(ordemId)); }
    @Operation(summary = "Aprovar orçamento inicial", description = "Clientes só podem decidir sobre ordens vinculadas à própria conta", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("cliente:decidir-orcamento")
    @PostMapping("/{ordemId}/orcamento/aprovacao")
    public ResponseEntity<Void> aprovar(@PathVariable UUID ordemId, Principal autenticacao) {
        validarAcessoDoCliente(ordemId, autenticacao);
        ordens.aprovarOrcamento(ordemId); return concluido();
    }
    @Operation(summary = "Reprovar orçamento inicial", description = "Clientes só podem decidir sobre ordens vinculadas à própria conta", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("cliente:decidir-orcamento")
    @PostMapping("/{ordemId}/orcamento/reprovacao")
    public ResponseEntity<Void> reprovar(@PathVariable UUID ordemId, Principal autenticacao) {
        validarAcessoDoCliente(ordemId, autenticacao);
        ordens.reprovarOrcamento(ordemId); return concluido();
    }
    @Operation(summary = "Aprovar serviço adicional", description = "Clientes só podem decidir sobre ordens vinculadas à própria conta", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("cliente:decidir-orcamento")
    @PostMapping("/{ordemId}/servicos/{servicoId}/aprovacao")
    public ResponseEntity<Void> aprovarAdicional(@PathVariable UUID ordemId, @PathVariable UUID servicoId, Principal autenticacao) {
        validarAcessoDoCliente(ordemId, autenticacao);
        ordens.aprovarServicoAdicional(ordemId, servicoId); return concluido();
    }
    @Operation(summary = "Recusar serviço adicional", description = "Clientes só podem decidir sobre ordens vinculadas à própria conta", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("cliente:decidir-orcamento")
    @PostMapping("/{ordemId}/servicos/{servicoId}/recusa")
    public ResponseEntity<Void> recusarAdicional(@PathVariable UUID ordemId, @PathVariable UUID servicoId, Principal autenticacao) {
        validarAcessoDoCliente(ordemId, autenticacao);
        ordens.recusarServicoAdicional(ordemId, servicoId); return concluido();
    }
    @Operation(summary = "Iniciar ou retomar execução", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:executar")
    @PostMapping("/{ordemId}/execucao")
    public ResponseEntity<Void> executar(@PathVariable UUID ordemId) { ordens.iniciarExecucao(ordemId); return concluido(); }
    @Operation(summary = "Iniciar execução de serviço", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:executar")
    @PostMapping("/{ordemId}/servicos/{servicoId}/execucao")
    public ResponseEntity<Void> executarServico(@PathVariable UUID ordemId, @PathVariable UUID servicoId) { ordens.iniciarExecucaoServico(ordemId, servicoId); return concluido(); }
    @Operation(summary = "Registrar consumo de item do serviço",
            description = "Exige o escopo ordem:executar. O consumo não desconta novamente o estoque reservado.",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Consumo registrado"),
                    @ApiResponse(responseCode = "401", description = "Autenticação ausente ou inválida"),
                    @ApiResponse(responseCode = "403", description = "Escopo insuficiente")
            })
    @Secured("ordem:executar")
    @PostMapping("/{ordemId}/servicos/{servicoId}/itens/{itemId}/consumo")
    public ResponseEntity<Void> consumirItem(@PathVariable UUID ordemId, @PathVariable UUID servicoId, @PathVariable UUID itemId) {
        ordens.registrarConsumoItem(ordemId, servicoId, itemId);
        return concluido();
    }
    @Operation(summary = "Concluir serviço", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:finalizar")
    @PostMapping("/{ordemId}/servicos/{servicoId}/conclusao")
    public ResponseEntity<Void> concluirServico(@PathVariable UUID ordemId, @PathVariable UUID servicoId) { ordens.concluirServico(ordemId, servicoId); return concluido(); }
    @Operation(summary = "Finalizar execução pelo mecânico", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:finalizar")
    @PostMapping("/{ordemId}/finalizacao")
    public ResponseEntity<Void> finalizar(@PathVariable UUID ordemId) { ordens.finalizarExecucao(ordemId); return concluido(); }
    @Operation(summary = "Encerrar ordem pelo atendente", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:encerrar")
    @PostMapping("/{ordemId}/encerramento")
    public ResponseEntity<Void> encerrar(@PathVariable UUID ordemId) { ordens.finalizarPeloAtendente(ordemId); return concluido(); }
    @Operation(summary = "Registrar entrega", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:registrar-entrega")
    @PostMapping("/{ordemId}/entrega")
    public ResponseEntity<Void> entregar(@PathVariable UUID ordemId, @RequestBody Entrega r) {
        if (r.numeroOrdem() == null || r.clienteId() == null) throw new IllegalArgumentException("Número da ordem e cliente são obrigatórios");
        ordens.registrarEntrega(ordemId, r.numeroOrdem(), r.clienteId()); return concluido();
    }
    @Operation(summary = "Adicionar item ao serviço", responses = @ApiResponse(responseCode = "201", description = "Criado"))
    @Secured("ordem:diagnosticar")
    @PostMapping("/{ordemId}/servicos/{servicoId}/itens")
    public ResponseEntity<DadosItemDoServico> adicionarItem(@PathVariable UUID ordemId, @PathVariable UUID servicoId, @RequestBody Item r) {
        if (r.itemEstoqueId() == null || r.quantidade() == null || r.precoUnitario() == null) throw new IllegalArgumentException("Item de estoque, quantidade e preço são obrigatórios");
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(itens.adicionar(ordemId, servicoId, r.itemEstoqueId(), r.quantidade(), r.precoUnitario()));
    }
    @Operation(summary = "Cancelar item do serviço", responses = @ApiResponse(responseCode = "204", description = "Operação concluída"))
    @Secured("ordem:diagnosticar")
    @DeleteMapping("/{ordemId}/servicos/{servicoId}/itens/{itemId}")
    public ResponseEntity<Void> cancelarItem(@PathVariable UUID ordemId, @PathVariable UUID servicoId, @PathVariable UUID itemId) { itens.cancelar(ordemId, servicoId, itemId); return concluido(); }
    private void validarServico(Servico r) { if (r.servicoId() == null) throw new IllegalArgumentException("Serviço é obrigatório"); }
    private void validarAcessoDoCliente(UUID ordemId, Principal autenticacao) {
        UUID clienteId = contas.clienteIdVinculado(autenticacao.getName()).orElseThrow(OrdemNaoEncontradaException::new);
        if (!consulta.pertenceCliente(ordemId, clienteId)) throw new OrdemNaoEncontradaException();
    }
    private ResponseEntity<Void> concluido() { return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build(); }
    public record Recebimento(UUID clienteId, UUID veiculoId, List<UUID> servicosSolicitados) { }
    public record OrdemCriada(UUID id) { }
    public record Servico(UUID servicoId) { }
    public record Entrega(UUID numeroOrdem, UUID clienteId) { }
    public record Item(UUID itemEstoqueId, Integer quantidade, BigDecimal precoUnitario) { }
}
