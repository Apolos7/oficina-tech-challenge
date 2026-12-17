package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.port.in.GestaoContasProfissionais;
import br.com.fiap.oficina.application.seguranca.DadosContaProfissional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
public final class ContasProfissionaisController {
    private final GestaoContasProfissionais gestao;

    public ContasProfissionaisController(GestaoContasProfissionais gestao) { this.gestao = gestao; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DadosContaProfissional criar(@Valid @RequestBody RequisicaoCriacao requisicao) {
        return gestao.criar(requisicao.username(), requisicao.initialPassword(), requisicao.roles());
    }

    @GetMapping
    public List<DadosContaProfissional> listar() { return gestao.listar(); }

    public record RequisicaoCriacao(@NotBlank String username, @NotBlank @Size(min = 12) String initialPassword,
                                   @NotEmpty List<@NotBlank String> roles) { }
}
