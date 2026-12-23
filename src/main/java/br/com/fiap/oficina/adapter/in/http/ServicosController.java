package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.port.in.GestaoServicos;
import br.com.fiap.oficina.application.port.in.ConsultaTempoMedioServico;
import br.com.fiap.oficina.application.servico.TempoMedioServico;
import br.com.fiap.oficina.application.servico.DadosServico;
import br.com.fiap.oficina.application.servico.ServicoNaoEncontradoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/servicos")
public class ServicosController {
    private final GestaoServicos servicos;
    private final ConsultaTempoMedioServico tempos;

    public ServicosController(GestaoServicos servicos, ConsultaTempoMedioServico tempos) { this.servicos = servicos; this.tempos = tempos; }

    @Operation(summary = "Consultar tempo médio de execução em segundos", responses = {
            @ApiResponse(responseCode = "200", description = "Indicador encontrado"),
            @ApiResponse(responseCode = "404", description = "Serviço não encontrado")})
    @Secured("servico:consultar")
    @GetMapping("/{id}/tempo-medio")
    public ResponseEntity<TempoMedioServico> tempoMedio(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tempos.consultar(id));
    }

    @Operation(summary = "Cadastrar serviço", responses = {@ApiResponse(responseCode = "201", description = "Serviço cadastrado"), @ApiResponse(responseCode = "400", description = "Dados inválidos")})
    @Secured("servico:cadastrar")
    @PostMapping
    public ResponseEntity<DadosServico> cadastrar(@RequestBody RequisicaoServico requisicao, UriComponentsBuilder uri) {
        requisicao.validar();
        DadosServico servico = servicos.cadastrar(requisicao.descricao(), requisicao.preco());
        return ResponseEntity.created(uri.path("/api/servicos/{id}").buildAndExpand(servico.id()).toUri())
                .cacheControl(CacheControl.noStore()).body(servico);
    }

    @Operation(summary = "Consultar serviço", responses = {@ApiResponse(responseCode = "200", description = "Serviço encontrado"), @ApiResponse(responseCode = "404", description = "Serviço não encontrado")})
    @Secured("servico:consultar")
    @GetMapping("/{id}")
    public ResponseEntity<DadosServico> consultar(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(servicos.consultar(id).orElseThrow(ServicoNaoEncontradoException::new));
    }

    @Operation(summary = "Listar serviços")
    @Secured("servico:consultar")
    @GetMapping
    public ResponseEntity<List<DadosServico>> listar() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(servicos.listar());
    }

    @Operation(summary = "Atualizar serviço", responses = {@ApiResponse(responseCode = "200", description = "Serviço atualizado"), @ApiResponse(responseCode = "400", description = "Dados inválidos"), @ApiResponse(responseCode = "404", description = "Serviço não encontrado")})
    @Secured("servico:atualizar")
    @PutMapping("/{id}")
    public ResponseEntity<DadosServico> atualizar(@PathVariable UUID id, @RequestBody RequisicaoServico requisicao) {
        requisicao.validar();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(servicos.atualizar(id, requisicao.descricao(), requisicao.preco()));
    }

    @Operation(summary = "Excluir serviço", responses = {@ApiResponse(responseCode = "204", description = "Serviço excluído"), @ApiResponse(responseCode = "404", description = "Serviço não encontrado"), @ApiResponse(responseCode = "409", description = "Serviço vinculado")})
    @Secured("servico:excluir")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable UUID id) {
        servicos.excluir(id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    public record RequisicaoServico(String descricao, BigDecimal preco) {
        void validar() {
            if (preco == null) throw new IllegalArgumentException("Preço é obrigatório");
        }
    }
}
