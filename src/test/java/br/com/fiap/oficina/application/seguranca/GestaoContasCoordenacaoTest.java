package br.com.fiap.oficina.application.seguranca;

import br.com.fiap.oficina.application.port.out.CodificadorDeSenha;
import br.com.fiap.oficina.application.port.out.RepositorioContas;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GestaoContasCoordenacaoTest {
    private final RepositorioContas repositorio = mock(RepositorioContas.class);
    private final CodificadorDeSenha codificador = mock(CodificadorDeSenha.class);
    private final GestaoContasCoordenacao gestao = new GestaoContasCoordenacao(repositorio, codificador);

    @Test
    void criaContaDeClienteNormalizandoUsuarioEAssociandoPapel() {
        UUID clienteId = UUID.randomUUID();
        when(repositorio.papeisExistem(Set.of("CLIENTE"))).thenReturn(true);
        when(codificador.codificar("SenhaInicialSegura123")).thenReturn("hash");

        DadosConta conta = gestao.criarParaCliente(" Ana.Cliente ", "SenhaInicialSegura123", clienteId);

        assertEquals("ana.cliente", conta.nomeUsuario());
        assertEquals(List.of("CLIENTE"), conta.papeis());
        verify(repositorio).salvarParaCliente(any(UUID.class), eq("ana.cliente"), eq("hash"), eq(clienteId),
                eq(Set.of("CLIENTE")));
    }

    @Test
    void impedeCriacaoDeContaClienteSemVinculoPeloFluxoAdministrativo() {
        assertThrows(IllegalArgumentException.class,
                () -> gestao.criar("ana", "SenhaInicialSegura123", List.of("CLIENTE")));

        verifyNoInteractions(repositorio, codificador);
        verify(repositorio, never()).salvarParaCliente(any(), any(), any(), any(), any());
    }

    @Test
    void rejeitaNomeDeUsuarioJaCadastrado() {
        when(repositorio.existeUsuario("ana")).thenReturn(true);

        assertThrows(NomeUsuarioJaCadastradoException.class,
                () -> gestao.criarParaCliente(" Ana ", "SenhaInicialSegura123", UUID.randomUUID()));

        verify(repositorio, never()).salvarParaCliente(any(), any(), any(), any(), any());
    }

    @Test
    void informaSeContaAindaPrecisaTrocarSenhaInicial() {
        when(repositorio.senhaInicialPendente("ana")).thenReturn(true);

        assertEquals(true, gestao.senhaInicialPendente(" Ana "));
        verify(repositorio).senhaInicialPendente("ana");
    }

    @Test
    void trocaSenhaInicialERemoveObrigacao() {
        when(repositorio.hashSenha("ana")).thenReturn(Optional.of("hash-anterior"));
        when(codificador.corresponde("SenhaNovaSegura123", "hash-anterior")).thenReturn(false);
        when(codificador.codificar("SenhaNovaSegura123")).thenReturn("hash-novo");
        when(repositorio.atualizarSenha("ana", "hash-anterior", "hash-novo")).thenReturn(true);

        gestao.alterarPropriaSenha(" Ana ", "SenhaNovaSegura123");

        verify(repositorio).atualizarSenha("ana", "hash-anterior", "hash-novo");
    }

    @Test
    void naoAceitaReutilizarSenhaAtual() {
        when(repositorio.hashSenha("ana")).thenReturn(Optional.of("hash-anterior"));
        when(codificador.corresponde("SenhaAtualSegura123", "hash-anterior")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> gestao.alterarPropriaSenha("ana", "SenhaAtualSegura123"));

        verify(repositorio, never()).atualizarSenha(any(), any(), any());
    }
}
