package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.ordemservico.DadosConsultaOS;
import br.com.fiap.oficina.application.ordemservico.DadosVinculoItemEstoque;
import br.com.fiap.oficina.application.port.out.LeituraOrdensDeServico;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.ServicoDaOS;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class LeituraOrdensDeServicoJdbc implements LeituraOrdensDeServico {
    private static final String RESUMO = "SELECT o.id, o.status, c.id AS cliente_id, c.nome, c.documento, v.id AS veiculo_id, v.placa, v.marca, v.modelo, v.ano FROM ordem_servico o JOIN cliente c ON c.id = o.cliente_id JOIN veiculo v ON v.id = o.veiculo_id";
    private static final RowMapper<DadosConsultaOS.Resumo> MAPEADOR = (rs, n) -> new DadosConsultaOS.Resumo(
            rs.getObject("id", UUID.class), new DadosConsultaOS.Cliente(rs.getObject("cliente_id", UUID.class), rs.getString("nome"), rs.getString("documento")),
            new DadosConsultaOS.Veiculo(rs.getObject("veiculo_id", UUID.class), rs.getString("placa"), rs.getString("marca"), rs.getString("modelo"), rs.getInt("ano")),
            OrdemDeServico.Status.valueOf(rs.getString("status")));
    private final JdbcTemplate jdbc;
    public LeituraOrdensDeServicoJdbc(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @Override
    public List<DadosConsultaOS.Resumo> listar(UUID clienteId, UUID veiculoId, OrdemDeServico.Status status) {
        StringBuilder sql = new StringBuilder(RESUMO).append(" WHERE 1=1");
        ArrayList<Object> parametros = new ArrayList<>();
        if (clienteId != null) { sql.append(" AND o.cliente_id = ?"); parametros.add(clienteId); }
        if (veiculoId != null) { sql.append(" AND o.veiculo_id = ?"); parametros.add(veiculoId); }
        if (status != null) { sql.append(" AND o.status = ?"); parametros.add(status.name()); }
        return jdbc.query(sql.append(" ORDER BY o.id").toString(), MAPEADOR, parametros.toArray());
    }
    @Override
    public Optional<DadosConsultaOS.Resumo> resumo(UUID id) { return jdbc.query(RESUMO + " WHERE o.id = ?", MAPEADOR, id).stream().findFirst(); }
    @Override
    public List<DadosConsultaOS.Servico> servicos(UUID id) {
        var itens = jdbc.query("SELECT i.*, e.descricao FROM item_do_servico i JOIN servico_os s ON s.id = i.servico_os_id JOIN item_estoque e ON e.id = i.item_estoque_id WHERE s.ordem_servico_id = ? ORDER BY i.id", (rs, n) -> new ItemComServico(rs.getObject("servico_os_id", UUID.class), new DadosConsultaOS.Item(rs.getObject("id", UUID.class), rs.getObject("item_estoque_id", UUID.class), rs.getString("descricao"), rs.getInt("quantidade"), rs.getBigDecimal("preco_unitario_aplicado"), rs.getString("status"))), id);
        return jdbc.query("SELECT * FROM servico_os WHERE ordem_servico_id = ? ORDER BY id", (rs, n) -> {
            UUID servicoOs = rs.getObject("id", UUID.class);
            return new DadosConsultaOS.Servico(servicoOs, rs.getObject("servico_id", UUID.class), rs.getString("descricao"), rs.getBigDecimal("preco_aplicado"), rs.getBoolean("adicional"), rs.getString("situacao_orcamentaria"), rs.getString("situacao_execucao"), itens.stream().filter(i -> i.servicoId().equals(servicoOs)).map(ItemComServico::item).toList());
        }, id);
    }
    @Override
    public List<DadosConsultaOS.Pendencia> pendencias(UUID id) {
        return jdbc.query("SELECT p.* FROM pendencia_estoque p JOIN item_do_servico i ON i.id = p.item_do_servico_id JOIN servico_os s ON s.id = i.servico_os_id WHERE s.ordem_servico_id = ? ORDER BY p.item_do_servico_id", (rs, n) -> new DadosConsultaOS.Pendencia(rs.getObject("item_estoque_id", UUID.class), rs.getObject("item_do_servico_id", UUID.class), rs.getInt("quantidade")), id);
    }
    @Override
    public Optional<List<DadosVinculoItemEstoque>> vinculosDoItemEstoque(UUID itemEstoqueId) {
        List<Optional<DadosVinculoItemEstoque>> linhas = jdbc.query("SELECT i.id AS item_do_servico_id, "
                        + "o.id AS ordem_servico_id, o.status AS status_ordem, s.id AS servico_da_os_id, "
                        + "s.servico_id, s.descricao AS descricao_servico, s.adicional, s.situacao_orcamentaria, "
                        + "s.situacao_execucao, i.quantidade, i.status AS status_item "
                        + "FROM item_estoque e LEFT JOIN item_do_servico i ON i.item_estoque_id = e.id "
                        + "LEFT JOIN servico_os s ON s.id = i.servico_os_id "
                        + "LEFT JOIN ordem_servico o ON o.id = s.ordem_servico_id "
                        + "WHERE e.id = ? ORDER BY o.id, s.id, i.id",
                (rs, n) -> {
                    UUID itemDoServicoId = rs.getObject("item_do_servico_id", UUID.class);
                    if (itemDoServicoId == null) return Optional.empty();
                    return Optional.of(new DadosVinculoItemEstoque(rs.getObject("ordem_servico_id", UUID.class),
                            OrdemDeServico.Status.valueOf(rs.getString("status_ordem")),
                            rs.getObject("servico_da_os_id", UUID.class), rs.getObject("servico_id", UUID.class),
                            rs.getString("descricao_servico"), rs.getBoolean("adicional"),
                            ServicoDaOS.SituacaoOrcamentaria.valueOf(rs.getString("situacao_orcamentaria")),
                            ServicoDaOS.SituacaoExecucao.valueOf(rs.getString("situacao_execucao")),
                            itemDoServicoId, rs.getInt("quantidade"),
                            ItemDoServico.Status.valueOf(rs.getString("status_item"))));
                }, itemEstoqueId);
        if (linhas.isEmpty()) return Optional.empty();
        return Optional.of(linhas.stream().flatMap(Optional::stream).toList());
    }
    private record ItemComServico(UUID servicoId, DadosConsultaOS.Item item) { }
}
