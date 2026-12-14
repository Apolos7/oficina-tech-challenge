package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.auditoria.AcessoHistoricoNegadoException;
import br.com.fiap.oficina.application.auditoria.ConsultarHistoricoAuditoria;
import br.com.fiap.oficina.application.auditoria.HistoricoAindaIndisponivelException;
import br.com.fiap.oficina.application.auditoria.IdentificadorUsuarioAutenticado;
import br.com.fiap.oficina.application.auditoria.TipoOperacaoAuditoria;
import br.com.fiap.oficina.application.auditoria.TipoRegistroAuditoria;
import br.com.fiap.oficina.application.port.in.GestaoClientes;
import br.com.fiap.oficina.application.port.in.GestaoVeiculos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ConsultaHistoricoAuditoriaIT {
    private record UsuarioTeste(String idUsuario) implements IdentificadorUsuarioAutenticado { }

    @Autowired ConsultarHistoricoAuditoria consulta;
    @Autowired GestaoClientes clientes;
    @Autowired GestaoVeiculos veiculos;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void limpar() {
        jdbc.update("DELETE FROM servico_AUD");
        jdbc.update("DELETE FROM veiculo_AUD");
        jdbc.update("DELETE FROM cliente_AUD");
        jdbc.update("DELETE FROM REVINFO");
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM cliente");
        jdbc.update("DELETE FROM servico");
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void limparAutenticacao() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void retornaOperacaoResponsavelCamposEProtegeDadosPessoais() {
        autenticar("user-123", "AUDITORIA_CONSULTAR");
        UUID clienteId = clientes.cadastrar("Ana Silva", "52998224725", "ana@example.com", "71999999999").id();

        var evento = consulta.consultar(TipoRegistroAuditoria.CLIENTE, clienteId).getFirst();

        assertEquals(clienteId, evento.registroId());
        assertEquals("user-123", evento.usuarioId());
        assertEquals(TipoOperacaoAuditoria.INCLUSAO, evento.operacao());
        assertEquals("[REDACTADO]", evento.alteracoes().get("documento").atual());
        assertEquals("[REDACTADO]", evento.alteracoes().get("email").atual());
        assertFalse(evento.alteracoes().toString().contains("52998224725"));
        assertFalse(evento.alteracoes().toString().contains("ana@example.com"));
    }

    @Test
    void consultaHistoricoDeVeiculoComCamposAlterados() {
        autenticar("auditor-veiculo", "AUDITORIA_CONSULTAR");
        UUID clienteId = clientes.cadastrar("Bia", "11144477735", "bia@example.com", "71988888888").id();
        UUID veiculoId = veiculos.cadastrar(clienteId, "ABC1234", "Fiat", "Uno", 2020).id();

        var evento = consulta.consultar(TipoRegistroAuditoria.VEICULO, veiculoId).getFirst();

        assertEquals(veiculoId, evento.registroId());
        assertEquals("auditor-veiculo", evento.usuarioId());
        assertEquals(TipoOperacaoAuditoria.INCLUSAO, evento.operacao());
        assertEquals("ABC1234", evento.alteracoes().get("placa").atual());
        assertEquals(clienteId, evento.alteracoes().get("clienteId").atual());
    }

    @Test
    void exigePermissaoEspecificaMesmoQuandoUsuarioEstaAutenticado() {
        autenticar("user-123", "ROLE_ADMIN");

        assertThrows(AcessoHistoricoNegadoException.class,
                () -> consulta.consultar(TipoRegistroAuditoria.CLIENTE, UUID.randomUUID()));
    }

    @Test
    void negaConsultaSemAutenticacaoEDevolveVazioParaRegistroSemHistorico() {
        assertThrows(AcessoHistoricoNegadoException.class,
                () -> consulta.consultar(TipoRegistroAuditoria.CLIENTE, UUID.randomUUID()));

        autenticar("auditor", "AUDITORIA_CONSULTAR");
        assertTrue(consulta.consultar(TipoRegistroAuditoria.CLIENTE, UUID.randomUUID()).isEmpty());
    }

    @Test
    void sinalizaQueHistoricoDeOsDependeDaPersistenciaDaOs() {
        autenticar("auditor", "AUDITORIA_CONSULTAR");

        assertThrows(HistoricoAindaIndisponivelException.class,
                () -> consulta.consultar(TipoRegistroAuditoria.ORDEM_DE_SERVICO, UUID.randomUUID()));
    }

    private static void autenticar(String usuario, String autoridade) {
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new UsuarioTeste(usuario), "", List.of(new SimpleGrantedAuthority(autoridade))));
        SecurityContextHolder.setContext(contexto);
    }
}
