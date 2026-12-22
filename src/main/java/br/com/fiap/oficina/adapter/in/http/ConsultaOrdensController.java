package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.ordemservico.DadosConsultaOS;
import br.com.fiap.oficina.application.ordemservico.DadosOrcamentoDaOS;
import br.com.fiap.oficina.application.port.in.ConsultaOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.domain.OrdemDeServico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ordens-servico")
public class ConsultaOrdensController {
    private final ConsultaOrdensDeServico consulta;
    private final GestaoContas contas;
    public ConsultaOrdensController(ConsultaOrdensDeServico consulta, GestaoContas contas) {
        this.consulta = consulta;
        this.contas = contas;
    }
    @Operation(summary = "Listar ordens de serviço", description = "Clientes consultam somente suas próprias ordens; o filtro clienteId é aplicado apenas aos demais papéis", responses = {@ApiResponse(responseCode = "200", description = "Ordens encontradas"), @ApiResponse(responseCode = "400", description = "Filtro inválido")})
    @Secured({"ordem:consultar", "ordem:consultar-propria"})
    @GetMapping
    public ResponseEntity<List<DadosConsultaOS.Resumo>> listar(@RequestParam(required = false) UUID clienteId,
            @RequestParam(required = false) UUID veiculoId, @RequestParam(required = false) OrdemDeServico.Status status,
            Principal autenticacao) {
        UUID clienteVinculado = contas.clienteIdVinculado(autenticacao.getName()).orElse(null);
        UUID clienteConsultado = clienteVinculado == null ? clienteId : clienteVinculado;
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(consulta.listar(clienteConsultado, veiculoId, status));
    }
    @Operation(summary = "Consultar ordem de serviço", description = "Clientes só podem consultar ordens vinculadas à própria conta", responses = {@ApiResponse(responseCode = "200", description = "Ordem encontrada"), @ApiResponse(responseCode = "404", description = "Ordem não encontrada ou não vinculada ao cliente autenticado")})
    @Secured({"ordem:consultar", "ordem:consultar-propria"})
    @GetMapping("/{id}")
    public ResponseEntity<DadosConsultaOS> consultar(@PathVariable UUID id, Principal autenticacao) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(detalhes(id, autenticacao));
    }
    @Operation(summary = "Consultar status da ordem", responses = {@ApiResponse(responseCode = "200", description = "Status encontrado"), @ApiResponse(responseCode = "404", description = "Ordem não encontrada")})
    @Secured({"ordem:consultar", "ordem:consultar-propria"})
    @GetMapping("/{id}/status")
    public ResponseEntity<StatusOrdem> status(@PathVariable UUID id, Principal autenticacao) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new StatusOrdem(detalhes(id, autenticacao).status()));
    }
    @Operation(summary = "Consultar orçamento atual", responses = {@ApiResponse(responseCode = "200", description = "Orçamento encontrado"), @ApiResponse(responseCode = "404", description = "Ordem não encontrada")})
    @Secured({"ordem:consultar", "ordem:consultar-propria"})
    @GetMapping("/{id}/orcamento")
    public ResponseEntity<DadosOrcamentoDaOS> orcamento(@PathVariable UUID id, Principal autenticacao) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(detalhes(id, autenticacao).orcamento());
    }
    private DadosConsultaOS detalhes(UUID id, Principal autenticacao) {
        UUID clienteId = contas.clienteIdVinculado(autenticacao.getName()).orElse(null);
        if (clienteId != null) {
            return consulta.consultar(id, clienteId).orElseThrow(OrdemNaoEncontradaException::new);
        }
        return consulta.consultar(id).orElseThrow(OrdemNaoEncontradaException::new);
    }
    public record StatusOrdem(OrdemDeServico.Status status) { }
}
