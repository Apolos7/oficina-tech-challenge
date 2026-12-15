package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.ServicoDaOS;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class RepositorioOrdensDeServicoPostgresql implements RepositorioOrdensDeServico {
    private final JdbcTemplate jdbc;
    private final EntityManager entityManager;

    public RepositorioOrdensDeServicoPostgresql(JdbcTemplate jdbc, EntityManager entityManager) {
        this.jdbc = jdbc;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<OrdemDeServico> buscarPorId(UUID id) {
        return jdbc.query("SELECT id, cliente_id, veiculo_id, status, forma_encerramento, orcamento_enviado, "
                        + "decisao_inicial_registrada, rodada_adicional_em_avaliacao FROM ordem_servico "
                        + "WHERE id = ? FOR UPDATE",
                (rs, row) -> OrdemDeServico.restaurar(rs.getObject("id", UUID.class),
                        rs.getObject("cliente_id", UUID.class), rs.getObject("veiculo_id", UUID.class),
                        carregarServicos(rs.getObject("id", UUID.class)),
                        OrdemDeServico.Status.valueOf(rs.getString("status")), rs.getBoolean("orcamento_enviado"),
                        rs.getBoolean("decisao_inicial_registrada"), rs.getBoolean("rodada_adicional_em_avaliacao"),
                        rs.getString("forma_encerramento") == null ? null
                                : OrdemDeServico.FormaEncerramento.valueOf(rs.getString("forma_encerramento"))), id)
                .stream().findFirst();
    }

    private List<ServicoDaOS> carregarServicos(UUID ordemId) {
        return jdbc.query("SELECT id, servico_id, descricao, preco_aplicado, adicional, situacao_orcamentaria, "
                        + "situacao_execucao FROM servico_os WHERE ordem_servico_id = ? ORDER BY id",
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
                            ServicoDaOS.SituacaoExecucao.valueOf(rs.getString("situacao_execucao")), itens);
                }, ordemId);
    }

    @Override
    public void salvar(OrdemDeServico ordem) {
        OrdemServicoAuditoriaJpa entidade = entityManager.find(OrdemServicoAuditoriaJpa.class, ordem.id());
        boolean nova = entidade == null;
        if (nova) {
            entidade = new OrdemServicoAuditoriaJpa();
            entidade.id = ordem.id();
        }
        entidade.clienteId = ordem.clienteId();
        entidade.veiculoId = ordem.veiculoId();
        entidade.status = ordem.status().name();
        entidade.formaEncerramento = ordem.formaEncerramento() == null ? null : ordem.formaEncerramento().name();
        entidade.orcamentoEnviado = ordem.enviado();
        entidade.decisaoInicialRegistrada = ordem.decisaoInicialRegistrada();
        entidade.rodadaAdicionalEmAvaliacao = ordem.rodadaAdicionalEmAvaliacao();
        if (nova) entityManager.persist(entidade);
        entityManager.flush();
        for (ServicoDaOS servico : ordem.servicos()) salvarServico(ordem.id(), servico);
        entityManager.flush();
    }

    private void salvarServico(UUID ordemId, ServicoDaOS servico) {
        ServicoOsAuditoriaJpa entidade = entityManager.find(ServicoOsAuditoriaJpa.class, servico.id());
        boolean nova = entidade == null;
        if (nova) {
            entidade = new ServicoOsAuditoriaJpa();
            entidade.id = servico.id();
        }
        entidade.ordemServicoId = ordemId;
        entidade.servicoId = servico.servicoId();
        entidade.descricao = servico.descricao();
        entidade.precoAplicado = servico.precoAplicado();
        entidade.adicional = servico.adicional();
        entidade.situacaoOrcamentaria = servico.situacaoOrcamentaria().name();
        entidade.situacaoExecucao = servico.situacaoExecucao().name();
        if (nova) entityManager.persist(entidade);
        entityManager.flush();
        for (ItemDoServico item : servico.itens()) salvarItem(servico.id(), item);
    }

    private void salvarItem(UUID servicoId, ItemDoServico item) {
        ItemServicoAuditoriaJpa entidade = entityManager.find(ItemServicoAuditoriaJpa.class, item.id());
        boolean nova = entidade == null;
        if (nova) {
            entidade = new ItemServicoAuditoriaJpa();
            entidade.id = item.id();
        }
        entidade.servicoOsId = servicoId;
        entidade.itemEstoqueId = item.itemEstoqueId();
        entidade.quantidade = item.quantidade();
        entidade.precoUnitarioAplicado = item.precoUnitarioAplicado();
        entidade.status = item.status().name();
        if (nova) entityManager.persist(entidade);
    }
}
