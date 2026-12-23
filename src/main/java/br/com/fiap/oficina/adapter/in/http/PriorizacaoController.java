package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.ordemservico.FilaPriorizacao;
import br.com.fiap.oficina.application.port.in.GestaoPriorizacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ordens-servico/priorizacao")
public class PriorizacaoController {
    private final GestaoPriorizacao priorizacao;

    public PriorizacaoController(GestaoPriorizacao priorizacao) { this.priorizacao = priorizacao; }

    @Operation(summary = "Consultar ordem de priorização", responses = @ApiResponse(responseCode = "200", description = "Fila atual"))
    @Secured("ordem:priorizar")
    @GetMapping
    public ResponseEntity<FilaPriorizacao> consultar() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(priorizacao.consultar());
    }

    @Operation(summary = "Substituir ordem de priorização", responses = {
            @ApiResponse(responseCode = "200", description = "Fila atualizada"),
            @ApiResponse(responseCode = "400", description = "Dados ou identificadores inválidos"),
            @ApiResponse(responseCode = "409", description = "Versão desatualizada ou ordem inelegível")})
    @Secured("ordem:priorizar")
    @PutMapping
    public ResponseEntity<FilaPriorizacao> substituir(@RequestBody RequisicaoPriorizacao requisicao) {
        if (requisicao.versao() == null || requisicao.versao() < 0) throw new IllegalArgumentException("Versão válida é obrigatória");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(priorizacao.substituir(requisicao.versao(), requisicao.ordens()));
    }

    public record RequisicaoPriorizacao(Long versao, List<UUID> ordens) { }
}
