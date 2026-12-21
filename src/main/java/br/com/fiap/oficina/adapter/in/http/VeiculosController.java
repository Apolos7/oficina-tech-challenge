package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.port.in.GestaoVeiculos;
import br.com.fiap.oficina.application.veiculo.DadosVeiculo;
import br.com.fiap.oficina.application.veiculo.VeiculoNaoEncontradoException;
import br.com.fiap.oficina.domain.ValidacaoPlaca;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class VeiculosController {
    private final GestaoVeiculos veiculos;
    public VeiculosController(GestaoVeiculos veiculos) { this.veiculos = veiculos; }

    @Operation(summary = "Cadastrar veículo para cliente", responses = {@ApiResponse(responseCode = "201", description = "Veículo cadastrado"), @ApiResponse(responseCode = "400", description = "Dados inválidos"), @ApiResponse(responseCode = "404", description = "Cliente não encontrado"), @ApiResponse(responseCode = "409", description = "Placa já cadastrada")})
    @Secured("veiculo:cadastrar")
    @PostMapping("/clientes/{clienteId}/veiculos")
    public ResponseEntity<DadosVeiculo> cadastrar(@PathVariable UUID clienteId, @RequestBody RequisicaoVeiculo requisicao, UriComponentsBuilder uri) {
        DadosVeiculo veiculo = veiculos.cadastrar(clienteId, requisicao.placa(), requisicao.marca(), requisicao.modelo(), requisicao.ano());
        return ResponseEntity.created(uri.path("/api/veiculos").queryParam("placa", veiculo.placa()).build().toUri())
                .cacheControl(CacheControl.noStore()).body(veiculo);
    }

    @Operation(summary = "Consultar veículo por placa", responses = {@ApiResponse(responseCode = "200", description = "Veículo encontrado"), @ApiResponse(responseCode = "400", description = "Placa inválida"), @ApiResponse(responseCode = "404", description = "Veículo não encontrado")})
    @Secured("veiculo:consultar")
    @GetMapping("/veiculos")
    public ResponseEntity<DadosVeiculo> consultar(@RequestParam String placa) {
        if (!ValidacaoPlaca.placaValida(placa)) throw new IllegalArgumentException("Placa inválida");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(veiculos.consultar(placa).orElseThrow(VeiculoNaoEncontradoException::new));
    }

    @Operation(summary = "Atualizar veículo do cliente", responses = {@ApiResponse(responseCode = "200", description = "Veículo atualizado"), @ApiResponse(responseCode = "400", description = "Dados inválidos"), @ApiResponse(responseCode = "404", description = "Cliente ou veículo não encontrado"), @ApiResponse(responseCode = "409", description = "Placa já cadastrada")})
    @Secured("veiculo:atualizar")
    @PutMapping("/clientes/{clienteId}/veiculos/{veiculoId}")
    public ResponseEntity<DadosVeiculo> atualizar(@PathVariable UUID clienteId, @PathVariable UUID veiculoId, @RequestBody RequisicaoVeiculo requisicao) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(veiculos.atualizar(clienteId, veiculoId,
                requisicao.placa(), requisicao.marca(), requisicao.modelo(), requisicao.ano()));
    }
    @Operation(summary = "Excluir veículo do cliente sem vínculos", responses = {
            @ApiResponse(responseCode = "204", description = "Veículo excluído"),
            @ApiResponse(responseCode = "404", description = "Cliente ou veículo não encontrado"),
            @ApiResponse(responseCode = "409", description = "Veículo possui vínculos")})
    @Secured("veiculo:excluir")
    @DeleteMapping("/clientes/{clienteId}/veiculos/{veiculoId}")
    public ResponseEntity<Void> excluir(@PathVariable UUID clienteId, @PathVariable UUID veiculoId) {
        veiculos.excluir(clienteId, veiculoId);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    public record RequisicaoVeiculo(String placa, String marca, String modelo, int ano) { }
}
