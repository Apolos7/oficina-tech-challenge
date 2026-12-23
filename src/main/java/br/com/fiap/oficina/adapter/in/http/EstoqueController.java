package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.estoque.DadosItemEstoque;
import br.com.fiap.oficina.application.estoque.ItemEstoqueNaoEncontradoException;
import br.com.fiap.oficina.application.ordemservico.DadosVinculoItemEstoque;
import br.com.fiap.oficina.application.port.in.ConsultaOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.domain.ItemEstoque;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/estoque")
public class EstoqueController {
    private final GestaoEstoque estoque;
    private final ConsultaOrdensDeServico consultaOrdens;
    public EstoqueController(GestaoEstoque estoque, ConsultaOrdensDeServico consultaOrdens) {
        this.estoque = estoque;
        this.consultaOrdens = consultaOrdens;
    }

    @Operation(summary = "Cadastrar item de estoque", responses = {@ApiResponse(responseCode = "201", description = "Item cadastrado"), @ApiResponse(responseCode = "400", description = "Dados inválidos")})
    @Secured("estoque:cadastrar")
    @PostMapping
    public ResponseEntity<DadosItemEstoque> cadastrar(@RequestBody CadastroItem requisicao, UriComponentsBuilder uri) {
        if (requisicao.tipo() == null || requisicao.quantidadeInicial() == null) throw new IllegalArgumentException("Tipo e quantidade inicial são obrigatórios");
        DadosItemEstoque item = estoque.cadastrar(requisicao.descricao(), requisicao.tipo(), requisicao.quantidadeInicial());
        return ResponseEntity.created(uri.path("/api/estoque/{id}").buildAndExpand(item.id()).toUri()).cacheControl(CacheControl.noStore()).body(item);
    }
    @Operation(summary = "Consultar item de estoque", responses = {@ApiResponse(responseCode = "200", description = "Item encontrado"), @ApiResponse(responseCode = "404", description = "Item não encontrado")})
    @Secured("estoque:consultar")
    @GetMapping("/{id}")
    public ResponseEntity<DadosItemEstoque> consultar(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(estoque.consultar(id).orElseThrow(ItemEstoqueNaoEncontradoException::new));
    }
    @Operation(summary = "Consultar ordens e itens de serviço associados ao item de estoque",
            description = "Retorna um vínculo por item de serviço, inclusive os cancelados. Uma lista vazia indica que o item existe, mas ainda não possui vínculos.",
            responses = {@ApiResponse(responseCode = "200", description = "Vínculos encontrados ou lista vazia"),
                    @ApiResponse(responseCode = "403", description = "Conta sem escopo estoque:consultar"),
                    @ApiResponse(responseCode = "404", description = "Item de estoque não encontrado")})
    @Secured("estoque:consultar")
    @GetMapping("/{id}/vinculos")
    public ResponseEntity<List<DadosVinculoItemEstoque>> consultarVinculos(@PathVariable UUID id) {
        List<DadosVinculoItemEstoque> vinculos = consultaOrdens.consultarVinculosDoItemEstoque(id)
                .orElseThrow(ItemEstoqueNaoEncontradoException::new);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(vinculos);
    }
    @Operation(summary = "Listar itens de estoque",
            description = "Exige estoque:listar ou estoque:consultar. Retorna itens e saldos disponíveis.",
            responses = {@ApiResponse(responseCode = "200", description = "Itens de estoque"),
                    @ApiResponse(responseCode = "401", description = "Autenticação ausente ou inválida"),
                    @ApiResponse(responseCode = "403", description = "Conta sem permissão de listagem")})
    @Secured({"estoque:listar", "estoque:consultar"})
    @GetMapping
    public ResponseEntity<List<DadosItemEstoque>> listar() { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(estoque.listar()); }
    @Operation(summary = "Atualizar descrição do item", responses = {@ApiResponse(responseCode = "200", description = "Item atualizado"), @ApiResponse(responseCode = "400", description = "Dados inválidos"), @ApiResponse(responseCode = "404", description = "Item não encontrado")})
    @Secured("estoque:atualizar")
    @PutMapping("/{id}")
    public ResponseEntity<DadosItemEstoque> atualizar(@PathVariable UUID id, @RequestBody AtualizacaoItem requisicao) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(estoque.atualizarDescricao(id, requisicao.descricao()));
    }
    @Operation(summary = "Registrar entrada manual", responses = {@ApiResponse(responseCode = "200", description = "Entrada registrada"), @ApiResponse(responseCode = "400", description = "Quantidade inválida"), @ApiResponse(responseCode = "404", description = "Item não encontrado")})
    @Secured("estoque:registrar-entrada")
    @PostMapping("/{id}/entradas")
    public ResponseEntity<DadosItemEstoque> entrada(@PathVariable UUID id, @RequestBody Entrada requisicao) {
        if (requisicao.quantidade() == null) throw new IllegalArgumentException("Quantidade é obrigatória");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(estoque.registrarEntrada(id, requisicao.quantidade()));
    }
    @Operation(summary = "Excluir item de estoque", responses = {@ApiResponse(responseCode = "204", description = "Item excluído"), @ApiResponse(responseCode = "404", description = "Item não encontrado"), @ApiResponse(responseCode = "409", description = "Item possui saldo ou vínculos")})
    @Secured("estoque:excluir")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable UUID id) { estoque.excluir(id); return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build(); }
    public record CadastroItem(String descricao, ItemEstoque.Tipo tipo, Integer quantidadeInicial) { }
    public record AtualizacaoItem(String descricao) { }
    public record Entrada(Integer quantidade) { }
}
