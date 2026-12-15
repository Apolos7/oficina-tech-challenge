package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.*;
import org.hibernate.envers.Audited;
import java.util.UUID;
import java.math.BigDecimal;

@Entity
@Table(name = "ordem_servico")
@Audited
class OrdemServicoAuditoriaJpa {
    @Version
    @Column(name = "versao")
    long versao;
    @Id
    @Column(name = "id")
    UUID id;

    @Column(name = "cliente_id")
    UUID clienteId;

    @Column(name = "veiculo_id")
    UUID veiculoId;

    @Column(name = "status")
    String status;

    @Column(name = "forma_encerramento")
    String formaEncerramento;

    @Column(name = "orcamento_enviado")
    boolean orcamentoEnviado;

    @Column(name = "decisao_inicial_registrada")
    boolean decisaoInicialRegistrada;

    @Column(name = "rodada_adicional_em_avaliacao")
    boolean rodadaAdicionalEmAvaliacao;

    protected OrdemServicoAuditoriaJpa() { }
}
