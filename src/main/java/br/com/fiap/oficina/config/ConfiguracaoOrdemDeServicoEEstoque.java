package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioItensEstoquePostgresql;
import br.com.fiap.oficina.adapter.out.persistence.LeituraOrdensDeServicoJdbc;
import br.com.fiap.oficina.adapter.out.persistence.RepositorioOrdensDeServicoPostgresql;
import br.com.fiap.oficina.adapter.out.persistence.RepositorioPriorizacaoJdbc;
import br.com.fiap.oficina.application.estoque.GerenciamentoEstoque;
import br.com.fiap.oficina.application.ordemservico.ConsultaOrcamentoDaOSHandler;
import br.com.fiap.oficina.application.ordemservico.ConsultaOrdensDeServicoHandler;
import br.com.fiap.oficina.application.ordemservico.CoordenacaoEstoqueDaOrdemDeServico;
import br.com.fiap.oficina.application.ordemservico.GestaoOrdensDeServicoCoordenacao;
import br.com.fiap.oficina.application.ordemservico.GestaoPedidosDeCompraCoordenacao;
import br.com.fiap.oficina.application.ordemservico.GestaoPriorizacaoHandler;
import br.com.fiap.oficina.application.ordemservico.PublicacaoDeNotificacoesDaOrdem;
import br.com.fiap.oficina.application.port.in.ConsultaOrcamentoDaOS;
import br.com.fiap.oficina.application.port.in.ConsultaOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoPedidosDeCompra;
import br.com.fiap.oficina.application.port.in.GestaoPriorizacao;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.LeituraOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.application.port.out.RepositorioPriorizacao;
import br.com.fiap.oficina.application.port.out.PublicadorDeNotificacoes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.Clock;

@Configuration
class ConfiguracaoOrdemDeServicoEEstoque {
    @Bean
    RepositorioPriorizacao repositorioPriorizacao(JdbcTemplate jdbc) { return new RepositorioPriorizacaoJdbc(jdbc); }

    @Bean
    GestaoPriorizacao gestaoPriorizacao(RepositorioPriorizacao fila, RepositorioOrdensDeServico ordens) {
        return new GestaoPriorizacaoHandler(fila, ordens);
    }
    @Bean
    Clock relogio() { return Clock.systemUTC(); }
    @Bean
    LeituraOrdensDeServico leituraOrdensDeServico(JdbcTemplate jdbc) { return new LeituraOrdensDeServicoJdbc(jdbc); }

    @Bean
    ConsultaOrdensDeServico consultaOrdensDeServico(LeituraOrdensDeServico leitura, ConsultaOrcamentoDaOS orcamentos) {
        return new ConsultaOrdensDeServicoHandler(leitura, orcamentos);
    }

    @Bean
    RepositorioOrdensDeServico repositorioOrdensDeServico(JdbcTemplate jdbc) {
        return new RepositorioOrdensDeServicoPostgresql(jdbc);
    }

    @Bean
    RepositorioItensEstoque repositorioItensEstoque(JdbcTemplate jdbc) {
        return new RepositorioItensEstoquePostgresql(jdbc);
    }

    @Bean
    GestaoItensDaOrdemDeServico gestaoItensDaOrdemDeServico(RepositorioOrdensDeServico ordens,
                                                           RepositorioItensEstoque estoque,
                                                           PublicacaoDeNotificacoesDaOrdem notificacoes) {
        return new CoordenacaoEstoqueDaOrdemDeServico(ordens, estoque, notificacoes);
    }

    @Bean
    GestaoPedidosDeCompra gestaoPedidosDeCompra(RepositorioOrdensDeServico ordens,
                                                RepositorioItensEstoque estoque) {
        return new GestaoPedidosDeCompraCoordenacao(ordens, estoque);
    }

    @Bean
    ConsultaOrcamentoDaOS consultaOrcamentoDaOS(RepositorioOrdensDeServico ordens) {
        return new ConsultaOrcamentoDaOSHandler(ordens);
    }

    @Bean
    GestaoEstoque gestaoEstoque(RepositorioItensEstoque estoque) {
        return new GerenciamentoEstoque(estoque);
    }

    @Bean
    GestaoOrdensDeServico gestaoOrdensDeServico(RepositorioOrdensDeServico ordens,
                                                RepositorioClientes clientes,
                                                RepositorioServicos servicos,
                                                RepositorioItensEstoque estoque,
                                                GestaoItensDaOrdemDeServico itens,
                                                PublicacaoDeNotificacoesDaOrdem notificacoes, Clock relogio,
                                                RepositorioPriorizacao priorizacao) {
        return new GestaoOrdensDeServicoCoordenacao(ordens, clientes, servicos, estoque, itens, notificacoes, relogio, priorizacao);
    }

    @Bean
    PublicacaoDeNotificacoesDaOrdem publicacaoDeNotificacoesDaOrdem(PublicadorDeNotificacoes publicador) {
        return new PublicacaoDeNotificacoesDaOrdem(publicador);
    }
}
