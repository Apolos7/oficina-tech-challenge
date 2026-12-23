package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.cliente.DadosCliente;
import br.com.fiap.oficina.application.port.in.GestaoClientes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import java.util.UUID;

@RestController
@RequestMapping("/api/clientes")
public class ClientesController {
    private final GestaoClientes clientes;

    public ClientesController(GestaoClientes clientes) {
        this.clientes = clientes;
    }

    @Operation(summary = "Cadastrar cliente", responses = {
            @ApiResponse(responseCode = "201", description = "Cliente cadastrado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content(schema = @Schema(implementation = ErroApi.class))),
            @ApiResponse(responseCode = "409", description = "Documento ou nome de usuário já cadastrado", content = @Content(schema = @Schema(implementation = ErroApi.class)))
    })
    @Secured("cliente:cadastrar")
    @PostMapping
    public ResponseEntity<DadosCliente> cadastrar(@RequestBody CadastroCliente requisicao, UriComponentsBuilder uri) {
        DadosCliente cliente = clientes.cadastrar(requisicao.nome(), requisicao.documento(), requisicao.email(),
                requisicao.telefone(), requisicao.nomeUsuario(), requisicao.senhaInicial());
        return ResponseEntity.created(uri.path("/api/clientes").queryParam("documento", cliente.documento()).build().toUri())
                .cacheControl(CacheControl.noStore()).body(cliente);
    }

    @Operation(summary = "Consultar cliente por CPF ou CNPJ", responses = {
            @ApiResponse(responseCode = "200", description = "Cliente encontrado"),
            @ApiResponse(responseCode = "400", description = "Documento não informado", content = @Content(schema = @Schema(implementation = ErroApi.class))),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content(schema = @Schema(implementation = ErroApi.class)))
    })
    @Secured("cliente:consultar")
    @GetMapping
    public ResponseEntity<DadosCliente> consultar(@RequestParam("documento") String documento) {
        if (documento.isBlank()) throw new IllegalArgumentException("Documento é obrigatório");
        DadosCliente cliente = clientes.consultar(documento).orElseThrow(ClienteNaoEncontradoException::new);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cliente);
    }

    @Operation(summary = "Atualizar cliente", responses = {
            @ApiResponse(responseCode = "200", description = "Cliente atualizado"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content(schema = @Schema(implementation = ErroApi.class))),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content(schema = @Schema(implementation = ErroApi.class)))
    })
    @Secured("cliente:atualizar")
    @PutMapping("/{id}")
    public ResponseEntity<DadosCliente> atualizar(@PathVariable UUID id, @RequestBody AtualizacaoCliente requisicao) {
        DadosCliente cliente = clientes.atualizar(id, requisicao.nome(), requisicao.email(), requisicao.telefone());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cliente);
    }

    @Operation(summary = "Excluir cliente sem vínculos", responses = {
            @ApiResponse(responseCode = "204", description = "Cliente excluído"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado"),
            @ApiResponse(responseCode = "409", description = "Cliente possui vínculos")})
    @Secured("cliente:excluir")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable UUID id) {
        clientes.excluir(id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    public record CadastroCliente(String nome, String documento, String email, String telefone,
                                  String nomeUsuario, String senhaInicial) { }
    public record AtualizacaoCliente(String nome, String email, String telefone) { }
}
