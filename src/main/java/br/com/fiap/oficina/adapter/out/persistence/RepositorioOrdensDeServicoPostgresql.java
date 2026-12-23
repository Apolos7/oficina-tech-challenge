package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.ordemservico.ReferenciaItemDoServico;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.ServicoDaOS;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public final class RepositorioOrdensDeServicoPostgresql implements RepositorioOrdensDeServico {
    private final JdbcTemplate jdbc;

    public RepositorioOrdensDeServicoPostgresql(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<OrdemDeServico> buscarPorId(UUID id) {
        return buscar(id, false);
    }

    @Override
    public Optional<OrdemDeServico> buscarParaAtualizacao(UUID id) {
        return buscar(id, true);
    }

    private Optional<OrdemDeServico> buscar(UUID id, boolean bloquear) {
        return jdbc.query("SELECT id, cliente_id, veiculo_id, status, forma_encerramento, orcamento_enviado, "
                        + "decisao_inicial_registrada, rodada_adicional_em_avaliacao FROM ordem_servico "
                        + "WHERE id = ?" + (bloquear ? " FOR UPDATE" : ""),
                (rs, row) -> OrdemDeServico.restaurar(rs.getObject("id", UUID.class),
                        rs.getObject("cliente_id", UUID.class), rs.getObject("veiculo_id", UUID.class),
                        carregarServicos(rs.getObject("id", UUID.class)),
                        OrdemDeServico.Status.valueOf(rs.getString("status")), rs.getBoolean("orcamento_enviado"),
                        rs.getBoolean("decisao_inicial_registrada"), rs.getBoolean("rodada_adicional_em_avaliacao"),
                        rs.getString("forma_encerramento") == null ? null
                                : OrdemDeServico.FormaEncerramento.valueOf(rs.getString("forma_encerramento"))), id)
                .stream().findFirst();
    }

    @Override
    public Optional<ReferenciaItemDoServico> buscarReferenciaDoItem(UUID itemDoServicoId) {
        return jdbc.query("SELECT s.ordem_servico_id, i.item_estoque_id FROM item_do_servico i "
                        + "JOIN servico_os s ON s.id = i.servico_os_id WHERE i.id = ?",
                (rs, row) -> new ReferenciaItemDoServico(rs.getObject("ordem_servico_id", UUID.class),
                        rs.getObject("item_estoque_id", UUID.class)), itemDoServicoId).stream().findFirst();
    }

    private List<ServicoDaOS> carregarServicos(UUID ordemId) {
        return jdbc.query("SELECT id, servico_id, descricao, preco_aplicado, adicional, situacao_orcamentaria, "
                        + "situacao_execucao, iniciado_em, concluido_em FROM servico_os WHERE ordem_servico_id = ? ORDER BY id",
                (rs, row) -> {
                    UUID servicoOsId = rs.getObject("id", UUID.class);
                    List<ItemDoServico> itens = jdbc.query("SELECT id, item_estoque_id, quantidade, "
                                    + "preco_unitario_aplicado, status FROM item_do_servico WHERE servico_os_id = ? ORDER BY id",
                            (item, itemRow) -> ItemDoServico.restaurar(item.getObject("id", UUID.class),
                                    item.getObject("item_estoque_id", UUID.class), item.getInt("quantidade"),
                                    item.getBigDecimal("preco_unitario_aplicado"),
                                    ItemDoServico.Status.valueOf(item.getString("status"))), servicoOsId);
                    return ServicoDaOS.restaurar(servicoOsId, rs.getObject("servico_id", UUID.class),
                            rs.getString("descricao"), rs.getBigDecimal("preco_aplicado"), rs.getBoolean("adicional"),
                            ServicoDaOS.SituacaoOrcamentaria.valueOf(rs.getString("situacao_orcamentaria")),
                            ServicoDaOS.SituacaoExecucao.valueOf(rs.getString("situacao_execucao")), itens,
                            instante(rs.getObject("iniciado_em", OffsetDateTime.class)),
                            instante(rs.getObject("concluido_em", OffsetDateTime.class)));
                }, ordemId);
    }

    @Override
    public void salvar(OrdemDeServico ordem) {
        int atualizada = jdbc.update("UPDATE ordem_servico SET cliente_id = ?, veiculo_id = ?, status = ?, "
                        + "forma_encerramento = ?, orcamento_enviado = ?, decisao_inicial_registrada = ?, "
                        + "rodada_adicional_em_avaliacao = ?, versao = versao + 1 WHERE id = ?",
                ordem.clienteId(), ordem.veiculoId(), ordem.status().name(), nome(ordem.formaEncerramento()),
                ordem.enviado(), ordem.decisaoInicialRegistrada(), ordem.rodadaAdicionalEmAvaliacao(), ordem.id());
        if (atualizada == 0) {
            jdbc.update("INSERT INTO ordem_servico (id, cliente_id, veiculo_id, status, forma_encerramento, "
                            + "orcamento_enviado, decisao_inicial_registrada, rodada_adicional_em_avaliacao) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", ordem.id(), ordem.clienteId(), ordem.veiculoId(),
                    ordem.status().name(), nome(ordem.formaEncerramento()), ordem.enviado(),
                    ordem.decisaoInicialRegistrada(), ordem.rodadaAdicionalEmAvaliacao());
        }
        for (ServicoDaOS servico : ordem.servicos()) salvarServico(ordem.id(), servico);
    }

    private void salvarServico(UUID ordemId, ServicoDaOS servico) {
        int atualizada = jdbc.update("UPDATE servico_os SET ordem_servico_id = ?, servico_id = ?, descricao = ?, "
                        + "preco_aplicado = ?, adicional = ?, situacao_orcamentaria = ?, situacao_execucao = ?, iniciado_em = ?, concluido_em = ? WHERE id = ?",
                ordemId, servico.servicoId(), servico.descricao(), servico.precoAplicado(), servico.adicional(),
                servico.situacaoOrcamentaria().name(), servico.situacaoExecucao().name(), data(servico.iniciadoEm()), data(servico.concluidoEm()), servico.id());
        if (atualizada == 0) jdbc.update("INSERT INTO servico_os (id, ordem_servico_id, servico_id, descricao, "
                        + "preco_aplicado, adicional, situacao_orcamentaria, situacao_execucao, iniciado_em, concluido_em) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                servico.id(), ordemId, servico.servicoId(), servico.descricao(), servico.precoAplicado(),
                servico.adicional(), servico.situacaoOrcamentaria().name(), servico.situacaoExecucao().name(),
                data(servico.iniciadoEm()), data(servico.concluidoEm()));
        for (ItemDoServico item : servico.itens()) salvarItem(servico.id(), item);
    }

    private void salvarItem(UUID servicoId, ItemDoServico item) {
        int atualizada = jdbc.update("UPDATE item_do_servico SET servico_os_id = ?, item_estoque_id = ?, "
                        + "quantidade = ?, preco_unitario_aplicado = ?, status = ? WHERE id = ?",
                servicoId, item.itemEstoqueId(), item.quantidade(), item.precoUnitarioAplicado(), item.status().name(), item.id());
        if (atualizada == 0) jdbc.update("INSERT INTO item_do_servico (id, servico_os_id, item_estoque_id, quantidade, "
                        + "preco_unitario_aplicado, status) VALUES (?, ?, ?, ?, ?, ?)", item.id(), servicoId,
                item.itemEstoqueId(), item.quantidade(), item.precoUnitarioAplicado(), item.status().name());
    }

    private String nome(OrdemDeServico.FormaEncerramento forma) { return forma == null ? null : forma.name(); }
    private static Instant instante(OffsetDateTime valor) { return valor == null ? null : valor.toInstant(); }
    private static OffsetDateTime data(Instant valor) { return valor == null ? null : valor.atOffset(ZoneOffset.UTC); }
}
