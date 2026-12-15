package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.*;
import org.hibernate.envers.Audited;
import java.util.UUID;
import java.math.BigDecimal;

@Entity
@Table(name = "servico_os")
@Audited
class ServicoOsAuditoriaJpa {
    @Id
    @Column(name = "id")
    UUID id;

    @Column(name = "ordem_servico_id")
    UUID ordemServicoId;

    @Column(name = "servico_id")
    UUID servicoId;

    @Column(name = "descricao")
    String descricao;

    @Column(name = "preco_aplicado")
    BigDecimal precoAplicado;

    @Column(name = "adicional")
    boolean adicional;

    @Column(name = "situacao_orcamentaria")
    String situacaoOrcamentaria;

    @Column(name = "situacao_execucao")
    String situacaoExecucao;

    protected ServicoOsAuditoriaJpa() { }
}
