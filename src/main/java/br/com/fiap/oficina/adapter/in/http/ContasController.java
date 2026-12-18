package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.application.seguranca.DadosConta;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/administracao/contas")
public class ContasController {
    private final GestaoContas gestao;

    public ContasController(GestaoContas gestao) { this.gestao = gestao; }

    @Secured("conta:criar")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DadosConta criar(@Valid @RequestBody RequisicaoCriacao requisicao) {
        return gestao.criar(requisicao.nomeUsuario(), requisicao.senhaInicial(), requisicao.papeis());
    }

    @Secured("conta:consultar")
    @GetMapping
    public List<DadosConta> listar() { return gestao.listar(); }

    public record RequisicaoCriacao(@NotBlank String nomeUsuario, @NotBlank @Size(min = 12) String senhaInicial,
                                   @NotEmpty List<@NotBlank String> papeis) { }
}
