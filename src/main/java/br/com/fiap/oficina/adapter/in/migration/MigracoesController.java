package br.com.fiap.oficina.adapter.in.migration;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/administracao/migrations")
@Tag(name = "Administração de migrations")
class MigracoesController {
    private final CoordenadorMigracoes coordenador;

    MigracoesController(CoordenadorMigracoes coordenador) { this.coordenador = coordenador; }

    @GetMapping
    @Operation(summary = "Consultar estado das migrations", description = "Lista migrations aplicadas, pendentes, fora de ordem e falhas conhecidas, sem expor scripts ou credenciais.")
    @ApiResponse(responseCode = "200", description = "Estado consultado")
    @ApiResponse(responseCode = "403", description = "Escopo migration:gerenciar ausente")
    EstadoMigracoes estado() { return coordenador.consultar(); }

    @PostMapping("/validar")
    @Operation(summary = "Validar arquivos e histórico de migrations")
    @ApiResponse(responseCode = "200", description = "Validação concluída")
    @ApiResponse(responseCode = "403", description = "Escopo migration:gerenciar ausente")
    ResponseEntity<ResultadoMigracao> validar() {
        var resultado = coordenador.validar();
        return ResponseEntity.status(resultado.sucesso() ? HttpStatus.OK : HttpStatus.CONFLICT).body(resultado);
    }

    @PostMapping("/executar")
    @Operation(summary = "Executar migrations pendentes do artefato implantado")
    @ApiResponse(responseCode = "200", description = "Migrations aplicadas e validadas")
    @ApiResponse(responseCode = "409", description = "Execução ou validação falhou")
    @ApiResponse(responseCode = "403", description = "Escopo migration:gerenciar ausente")
    ResponseEntity<ResultadoMigracao> executar() {
        var resultado = coordenador.executarMigracoes();
        return ResponseEntity.status(resultado.sucesso() ? HttpStatus.OK : HttpStatus.CONFLICT).body(resultado);
    }
}
