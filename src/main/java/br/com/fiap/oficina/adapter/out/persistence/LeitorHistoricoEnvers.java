package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.auditoria.AlteracaoCampoAuditoria;
import br.com.fiap.oficina.application.auditoria.EventoHistoricoAuditoria;
import br.com.fiap.oficina.application.auditoria.HistoricoAindaIndisponivelException;
import br.com.fiap.oficina.application.auditoria.LeitorHistoricoAuditoria;
import br.com.fiap.oficina.application.auditoria.TipoOperacaoAuditoria;
import br.com.fiap.oficina.application.auditoria.TipoRegistroAuditoria;
import jakarta.persistence.EntityManager;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class LeitorHistoricoEnvers implements LeitorHistoricoAuditoria {
    private static final Set<String> CAMPOS_SENSIVEIS_CLIENTE = Set.of("nome", "documento", "email", "telefone");
    private final EntityManager entityManager;

    public LeitorHistoricoEnvers(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventoHistoricoAuditoria> consultar(TipoRegistroAuditoria tipoRegistro, UUID registroId) {
        Class<?> tipoEntidade = tipoEntidade(tipoRegistro);
        AuditReader leitor = AuditReaderFactory.get(entityManager);
        List<?> revisoes = leitor.createQuery().forRevisionsOfEntity(tipoEntidade, false, true)
                .add(AuditEntity.id().eq(registroId))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();

        List<EventoHistoricoAuditoria> eventos = new ArrayList<>();
        Map<String, Object> estadoAnterior = Map.of();
        for (Object resultado : revisoes) {
            Object[] tupla = (Object[]) resultado;
            Object entidade = tupla[0];
            RevisaoAuditoria revisao = (RevisaoAuditoria) tupla[1];
            RevisionType tipo = (RevisionType) tupla[2];
            Map<String, Object> estadoAtual = tipo == RevisionType.DEL ? Map.of() : estado(entidade, tipoRegistro);
            eventos.add(new EventoHistoricoAuditoria(revisao.id, Instant.ofEpochMilli(revisao.instante), registroId,
                    tipoRegistro, operacao(tipo), revisao.actorId,
                    diferencas(estadoAnterior, estadoAtual, tipoRegistro)));
            if (tipo != RevisionType.DEL) estadoAnterior = estadoAtual;
        }
        return List.copyOf(eventos);
    }

    private static Class<?> tipoEntidade(TipoRegistroAuditoria tipo) {
        return switch (tipo) {
            case CLIENTE -> ClienteJpa.class;
            case VEICULO -> VeiculoJpa.class;
            case SERVICO -> ServicoJpa.class;
            case ORDEM_DE_SERVICO -> OrdemServicoAuditoriaJpa.class;
        };
    }

    private static Map<String, Object> estado(Object entidade, TipoRegistroAuditoria tipo) {
        Map<String, Object> estado = new LinkedHashMap<>();
        switch (tipo) {
            case CLIENTE -> {
                ClienteJpa cliente = (ClienteJpa) entidade;
                estado.put("nome", cliente.nome);
                estado.put("documento", cliente.documento);
                estado.put("email", cliente.email);
                estado.put("telefone", cliente.telefone);
            }
            case VEICULO -> {
                VeiculoJpa veiculo = (VeiculoJpa) entidade;
                estado.put("clienteId", veiculo.clienteId);
                estado.put("placa", veiculo.placa);
                estado.put("marca", veiculo.marca);
                estado.put("modelo", veiculo.modelo);
                estado.put("ano", veiculo.ano);
            }
            case SERVICO -> {
                ServicoJpa servico = (ServicoJpa) entidade;
                estado.put("descricao", servico.descricao);
                estado.put("preco", servico.preco);
            }
            case ORDEM_DE_SERVICO -> {
                OrdemServicoAuditoriaJpa ordem = (OrdemServicoAuditoriaJpa) entidade;
                estado.put("clienteId", ordem.clienteId);
                estado.put("veiculoId", ordem.veiculoId);
                estado.put("status", ordem.status);
                estado.put("formaEncerramento", ordem.formaEncerramento);
                estado.put("orcamentoEnviado", ordem.orcamentoEnviado);
                estado.put("decisaoInicialRegistrada", ordem.decisaoInicialRegistrada);
                estado.put("rodadaAdicionalEmAvaliacao", ordem.rodadaAdicionalEmAvaliacao);
            }
        }
        return estado;
    }

    private static Map<String, AlteracaoCampoAuditoria> diferencas(Map<String, Object> anterior,
                                                                   Map<String, Object> atual,
                                                                   TipoRegistroAuditoria tipo) {
        Map<String, AlteracaoCampoAuditoria> diferencas = new LinkedHashMap<>();
        Set<String> campos = new java.util.LinkedHashSet<>(anterior.keySet());
        campos.addAll(atual.keySet());
        for (String campo : campos) {
            Object valorAnterior = anterior.get(campo);
            Object valorAtual = atual.get(campo);
            if (!Objects.equals(valorAnterior, valorAtual)) {
                if (tipo == TipoRegistroAuditoria.CLIENTE && CAMPOS_SENSIVEIS_CLIENTE.contains(campo)) {
                    valorAnterior = valorAnterior == null ? null : "[REDACTADO]";
                    valorAtual = valorAtual == null ? null : "[REDACTADO]";
                }
                diferencas.put(campo, new AlteracaoCampoAuditoria(valorAnterior, valorAtual));
            }
        }
        return diferencas;
    }

    private static TipoOperacaoAuditoria operacao(RevisionType tipo) {
        return switch (tipo) {
            case ADD -> TipoOperacaoAuditoria.INCLUSAO;
            case MOD -> TipoOperacaoAuditoria.ALTERACAO;
            case DEL -> TipoOperacaoAuditoria.EXCLUSAO;
        };
    }
}
