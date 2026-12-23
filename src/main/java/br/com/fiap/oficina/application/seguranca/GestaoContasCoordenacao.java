package br.com.fiap.oficina.application.seguranca;

import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.application.port.out.RepositorioContas;
import br.com.fiap.oficina.application.port.out.CodificadorDeSenha;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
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
        Set<String> papeisNormalizados = normalizarPapeis(papeis);
        if (papeisNormalizados.contains("CLIENTE")) {
            throw new IllegalArgumentException("O papel CLIENTE só pode ser atribuído durante o cadastro do cliente");
        }
        return criarConta(nomeUsuario, senhaInicial, papeisNormalizados, null);
    }

    @Override
    @TransacaoDeEscrita
    public DadosConta criarParaCliente(String nomeUsuario, String senhaInicial, UUID clienteId) {
        Objects.requireNonNull(clienteId, "Cliente é obrigatório");
        return criarConta(nomeUsuario, senhaInicial, Set.of("CLIENTE"), clienteId);
    }

    private DadosConta criarConta(String nomeUsuario, String senhaInicial, Set<String> papeisNormalizados,
                                  UUID clienteId) {
        if (nomeUsuario == null || nomeUsuario.isBlank()) throw new IllegalArgumentException("Usuário é obrigatório");
        if (senhaInicial == null || senhaInicial.length() < 12) {
            throw new IllegalArgumentException("Senha inicial deve conter ao menos 12 caracteres");
        }
        String usuarioNormalizado = nomeUsuario.strip().toLowerCase(Locale.ROOT);
        if (contas.existeUsuario(usuarioNormalizado)) throw new NomeUsuarioJaCadastradoException();
        if (!contas.papeisExistem(papeisNormalizados)) throw new IllegalArgumentException("Papel desconhecido");
        UUID id = UUID.randomUUID();
        String hashSenha = codificador.codificar(senhaInicial);
        if (clienteId == null) {
            contas.salvar(id, usuarioNormalizado, hashSenha, papeisNormalizados);
        } else {
            contas.salvarParaCliente(id, usuarioNormalizado, hashSenha, clienteId, papeisNormalizados);
        }
        return new DadosConta(id, usuarioNormalizado, true, papeisNormalizados.stream().sorted().toList());
    }

    private Set<String> normalizarPapeis(List<String> papeis) {
        Objects.requireNonNull(papeis, "Papéis são obrigatórios");
        Set<String> papeisNormalizados = papeis.stream().map(papel -> {
                    if (papel == null) throw new IllegalArgumentException("Papel é obrigatório");
                    return papel.strip().toUpperCase(Locale.ROOT);
                })
                .collect(Collectors.toUnmodifiableSet());
        if (papeisNormalizados.isEmpty()) throw new IllegalArgumentException("Ao menos um papel é obrigatório");
        return papeisNormalizados;
    }

    @Override
    @TransacaoDeLeitura
    public boolean senhaInicialPendente(String nomeUsuario) {
        return contas.senhaInicialPendente(normalizarUsuario(nomeUsuario));
    }

    @Override
    @TransacaoDeEscrita
    public void alterarPropriaSenha(String nomeUsuario, String senhaNova) {
        String usuarioNormalizado = normalizarUsuario(nomeUsuario);
        if (senhaNova == null || senhaNova.length() < 12) {
            throw new IllegalArgumentException("Nova senha deve conter ao menos 12 caracteres");
        }
        String hashAtual = contas.hashSenha(usuarioNormalizado)
                .orElseThrow(() -> new IllegalArgumentException("Conta não encontrada"));
        if (codificador.corresponde(senhaNova, hashAtual)) {
            throw new IllegalArgumentException("A nova senha deve ser diferente da senha atual");
        }
        if (!contas.atualizarSenha(usuarioNormalizado, hashAtual, codificador.codificar(senhaNova))) {
            throw new IllegalStateException("A Conta foi alterada durante a troca de senha");
        }
    }

    @Override
    @TransacaoDeLeitura
    public Optional<UUID> clienteIdVinculado(String nomeUsuario) {
        return contas.clienteIdVinculado(normalizarUsuario(nomeUsuario));
    }

    private String normalizarUsuario(String nomeUsuario) {
        if (nomeUsuario == null || nomeUsuario.isBlank()) throw new IllegalArgumentException("Usuário é obrigatório");
        return nomeUsuario.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    @TransacaoDeLeitura
    public List<DadosConta> listar() {
        return contas.listar();
    }
}
