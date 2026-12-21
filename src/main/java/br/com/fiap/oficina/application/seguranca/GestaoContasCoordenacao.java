package br.com.fiap.oficina.application.seguranca;

import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.application.port.out.RepositorioContas;
import br.com.fiap.oficina.application.port.out.CodificadorDeSenha;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class GestaoContasCoordenacao implements GestaoContas {
    private final RepositorioContas contas;
    private final CodificadorDeSenha codificador;

    public GestaoContasCoordenacao(RepositorioContas contas, CodificadorDeSenha codificador) {
        this.contas = contas;
        this.codificador = codificador;
    }

    @Override
    @TransacaoDeEscrita
    public DadosConta criar(String nomeUsuario, String senhaInicial, List<String> papeis) {
        if (nomeUsuario == null || nomeUsuario.isBlank()) throw new IllegalArgumentException("Usuário é obrigatório");
        if (senhaInicial == null || senhaInicial.length() < 12) {
            throw new IllegalArgumentException("Senha inicial deve conter ao menos 12 caracteres");
        }
        Objects.requireNonNull(papeis, "Papéis são obrigatórios");
        Set<String> papeisNormalizados = papeis.stream().map(String::strip).map(papel -> papel.toUpperCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        if (papeisNormalizados.isEmpty()) throw new IllegalArgumentException("Ao menos um papel é obrigatório");
        String usuarioNormalizado = nomeUsuario.strip().toLowerCase(Locale.ROOT);
        if (contas.existeUsuario(usuarioNormalizado)) throw new IllegalArgumentException("Usuário já cadastrado");
        if (!contas.papeisExistem(papeisNormalizados)) throw new IllegalArgumentException("Papel desconhecido");
        UUID id = UUID.randomUUID();
        contas.salvar(id, usuarioNormalizado, codificador.codificar(senhaInicial), papeisNormalizados);
        return new DadosConta(id, usuarioNormalizado, true, papeisNormalizados.stream().sorted().toList());
    }

    @Override
    @TransacaoDeLeitura
    public List<DadosConta> listar() {
        return contas.listar();
    }
}
