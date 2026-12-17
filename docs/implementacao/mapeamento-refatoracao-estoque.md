# Mapeamento de refatoração — Ordem de Serviço e estoque

## Propósito e referência

Este documento identifica o código que precisa ser alinhado às definições atuais de serviços da OS, orçamento, ciclo dos itens, reserva, pendências e Pedido de Compra. Ele mapeia o estado atual do código e organiza as tasks de implementação; não substitui o [modelo de domínio](../ddd/modelo-de-dominio.md), os [requisitos funcionais](../requisitos-funcionais.md), a [matriz de transições](../matriz-transicoes-os.md) ou o [registro de pontos em aberto](../pontos-abertos.md). Não fixa assinaturas de métodos nem estruturas de persistência.

Revisão de 14/12/2026 sobre `main`, commit `ffd689a`. A matriz de transições e a priorização manual opcional já foram incorporadas à `main`. A única PR aberta identificada nesta revisão é a [#84 — registrar adoção do Hibernate Envers](https://github.com/Apolos7/oficina-tech-challenge/pull/84), documental e fora do escopo desta refatoração. As configurações de H2, Surefire/Failsafe, Flyway e a persistência do catálogo de Serviços já estão na `main`.

## Comportamento que o código deve refletir

1. Enquanto a OS está `RECEBIDA`, o atendente registra os serviços solicitados pelo cliente. A OS precisa ter ao menos um `ServicoDaOS` para iniciar o diagnóstico e enviar orçamento. Serviços descobertos pelo mecânico durante diagnóstico são incluídos como `ServicoDaOS` adicionais, com referência ao Serviço do catálogo, descrição e preço aplicado próprios.
2. Ao incluir um Item do Serviço, o caso de uso coordena a OS e o Item de Estoque: reserva a quantidade inteira se houver saldo suficiente; caso contrário, registra o item como `PENDENTE`, sem reduzir saldo nem reservar parcialmente. O estado do item e a situação orçamentária do serviço são independentes. Antes do envio da rodada, um item incluído por engano pode ser cancelado; permanece rastreável como `CANCELADO`, com a reserva devolvida ou a pendência removida.
3. Ao enviar o orçamento, a OS passa a `AGUARDANDO APROVAÇÃO` e a composição fica congelada. O cliente registra explicitamente a decisão sobre o orçamento inicial. A aprovação marca os serviços ativos enviados como `APROVADO`, mas a OS permanece aguardando até o mecânico iniciar a execução. A rejeição inicial finaliza a OS e cancela os itens ainda ativos.
4. Antes da primeira decisão do cliente sobre o orçamento inicial, o atendente também pode finalizar a OS. Essa ação deixa de ser permitida assim que o cliente aprova ou rejeita. O encerramento pelo atendente cancela os itens ativos, devolve reservas e remove pendências. O sistema precisa preservar a forma de encerramento para distingui-la da rejeição inicial e da conclusão pelo mecânico.
5. Durante a execução, o mecânico pode iniciar outro diagnóstico e incluir serviços adicionais. Ao reenviar o orçamento, a OS volta a `AGUARDANDO APROVAÇÃO`; serviços e itens já aprovados permanecem imutáveis. O cliente decide cada adicional individualmente. A recusa cancela somente aquele serviço e seus itens; resolvidas todas as decisões da rodada, a OS retorna à execução.
6. O mecânico só pode finalizar a OS após concluir todos os serviços aprovados. Um serviço que dependa de Item do Serviço `PENDENTE` aguarda o recebimento e a reserva desse item. Depois da finalização, o atendente registra a entrega. A priorização da OS é manual e opcional, sem critérios calculados e sem bloquear o início da execução.
7. O total aprovado é calculado pelos serviços ativos aprovados, incluindo seus itens; o total pendente, pelos serviços ativos ainda pendentes. Serviços recusados não entram em nenhum dos totais. O domínio não mantém um total histórico inicial separado do total atual. Pagamento continua fora do escopo.
8. O estoquista consulta as pendências do Item de Estoque. Um Pedido de Compra integral só pode ser gerado para Item do Serviço pendente cujo `ServicoDaOS` de origem esteja aprovado; aprovação anterior da OS não autoriza pedido para adicional pendente. O pedido referencia o UUID do Item do Serviço e representa a compra efetiva: não tem aprovação própria, não é parcial e não segue FIFO. No recebimento integral, o estoque é atualizado e a quantidade é reservada para o Item do Serviço de origem na mesma transação.

A situação orçamentária de `ServicoDaOS` (`PENDENTE`, `APROVADO`, `RECUSADO`) é distinta do ciclo de estoque de `ItemDoServico` (`RESERVADO`, `PENDENTE`, `UTILIZADO`, `CANCELADO`). Os agregados Ordem de Serviço e Item de Estoque protegem seus próprios estados. O caso de uso coordena as duas raízes e a transação; `ItemDoServico` mantém `itemEstoqueId`, e pendências e pedidos do estoque referenciam o UUID do Item do Serviço. O Item de Estoque não navega pela OS. A raiz protege as regras e transições de negócio; o caso de uso aplica a ação do perfil autorizado e coordena os agregados sem transferir para eles regras de autorização de usuário.

## Código da `main` afetado

| Arquivo ou área | Situação atual | Refatoração necessária |
| --- | --- | --- |
| `domain/OrdemDeServico.java` | Mantém listas separadas de `ServicoDaOS` e `ReparoAdicional`; usa orçamento único; permite diagnóstico sem exigir serviço; não implementa decisões por serviço, encerramento pelo atendente nem entrega. Seu enum não inclui `ENTREGUE`. | Unificar os serviços na coleção de `ServicoDaOS`; proteger as transições, a regra de ao menos um serviço, as decisões inicial e adicionais, a finalização e a entrega. Manter a forma de encerramento recuperável e coordenar o cancelamento de itens nos encerramentos aplicáveis. |
| `domain/ReparoAdicional.java` | Entidade separada com ciclo próprio de pendente, autorização, recusa e execução. | Remover a entidade separada. Representar um reparo adicional como `ServicoDaOS` com indicador de adicional e situação orçamentária. |
| `domain/ServicoDaOS.java` | Guarda referência ao Serviço, descrição, preço aplicado e itens; não expressa adicionalidade nem situação orçamentária. | Expressar adicionalidade e decisão orçamentária. Impedir execução de serviço pendente ou recusado e contribuir aos totais conforme sua situação. |
| `domain/Orcamento.java` | Guarda um total único e um estado global de decisão. | Retirar a decisão global e calcular os totais atual e pendente a partir dos serviços ativos. Permitir rodadas adicionais sem apagar decisões anteriores nem duplicar totais históricos. |
| `domain/ItemDoServico.java` | Inicia em `PREVISTO`; não tem estado `PENDENTE`; reserva e cancelamento seguem o ciclo anterior à decisão do orçamento. | Remover `PREVISTO`; implementar o ciclo acordado independente da situação orçamentária e manter itens cancelados rastreáveis na OS. |
| `domain/ItemEstoque.java` | Controla tipo, descrição, saldo, entrada e reserva simples; não registra pendências nem pedidos. | Proteger reserva integral, pendências por UUID do Item do Serviço, remoção de pendências, Pedido de Compra e recebimento integral. |
| Testes de `OrdemDeServico`, `ServicoDaOS`, `ReparoAdicional` e `ItemDoServico` | Cobrem as regras e entidades atuais, inclusive `PREVISTO`, orçamento global e reparo adicional separado. | Substituir e ampliar testes de comportamento pela raiz da OS: orçamento inicial, rodadas adicionais, limites por serviço, encerramento pelos três caminhos, ao menos um serviço, entrega e transições inválidas sem mutação. |
| Testes de `ItemEstoque` | Cobrem entrada e reserva de saldo, sem pendências, compras ou coordenação integral. | Cobrir saldo suficiente/insuficiente, pendência, cancelamento, liberação de reserva, compra integral, recebimento e operações inválidas. |
| Casos de uso, portas e persistência da OS/estoque | Existem casos de uso e adaptadores JDBC para cliente, veículo e Serviço; ainda não há casos de uso, portas ou persistência para OS e estoque. | Criar a coordenação de OS e Item de Estoque na camada de aplicação, unidade transacional com rollback, persistência e consultas necessárias. Manter regras e invariantes dentro das respectivas raízes. |

A persistência da OS deve preservar serviços, decisões, itens, vínculos UUID, pendências, pedidos e a forma de encerramento exigida pelos RF-35 e RF-36. A implementação não deve introduzir dependências de banco no domínio nem permitir que uma raiz altere o estado interno da outra.

## Tasks e dependências

As issues existentes cobrem os pontos de implementação deste mapa. As descrições foram alinhadas às decisões atuais: #72 inclui a consulta de pendências, #73 inclui a forma de encerramento, e #48 ficou dedicado à comprovação das garantias específicas do banco de produção. Não surgiu uma task independente que exija nova issue.

| Ordem | Issue | Entrega | Dependências e condição |
| --- | --- | --- | --- |
| 1 | [#69 — OF-T20: refatorar serviços e orçamento](https://github.com/Apolos7/oficina-tech-challenge/issues/69) | Unificar serviço inicial e adicional em `ServicoDaOS`, mover a decisão orçamentária para o serviço e calcular totais. | Executável agora; #23, #24 e #30 estão fechadas. |
| 2 | [#70 — OF-T21: ciclos de diagnóstico e decisões do orçamento](https://github.com/Apolos7/oficina-tech-challenge/issues/70) | Regras de transição, orçamento inicial e adicionais, encerramento pelo atendente, conclusão pelo mecânico e entrega ao cliente. | Depende de #69. |
| 3 | [#71 — OF-T22: ciclo dos itens e operações de estoque](https://github.com/Apolos7/oficina-tech-challenge/issues/71) | Estados do item, reserva imediata, pendências e cancelamentos com efeitos no estoque. | Depende de #69; pode ser desenvolvido em paralelo com #70. |
| 4 | [#73 — OF-T24: persistir OS, estoque e vínculos](https://github.com/Apolos7/oficina-tech-challenge/issues/73) | Portas, adaptadores, migrations, recuperação dos estados (incluindo `ENTREGUE` e a forma de encerramento) e unidade transacional. | Depende de #69, #70 e #71; pré-requisitos #29 e #44 estão fechados. |
| 5 | [#31 — OF-T11: integrar reserva imediata e pendência](https://github.com/Apolos7/oficina-tech-challenge/issues/31) | Casos de uso que coordenam OS e Item de Estoque ao incluir/cancelar itens e encerrar a OS, com atomicidade. | Depende de #70, #71 e #73. |
| 6a | [#72 — OF-T23: pedidos de compra e recebimento](https://github.com/Apolos7/oficina-tech-challenge/issues/72) | Consultar pendências, gerar Pedido de Compra integral e receber/reservar para o Item do Serviço de origem. | Depende de #71, #31 e #73. |
| 6b | [#74 — OF-T25: consultas e contratos dos totais](https://github.com/Apolos7/oficina-tech-challenge/issues/74) | Expor total aprovado e total pendente conforme o estado atual da OS. | Depende de #69, #70 e #73; pode avançar em paralelo com #72. |
| 7 | [#75 — OF-T26: validar fluxos integrados](https://github.com/Apolos7/oficina-tech-challenge/issues/75) | Testes `*IT` via `verify` em H2, cobrindo transições até a entrega, estoque, compras e rollback. | Depende de #69–#74 e #31. |
| 8 | [#48 — OF-T14: comprovar concorrência no banco de produção](https://github.com/Apolos7/oficina-tech-challenge/issues/48) | Verificar concorrência real para saldo final, geração duplicada de pedido e atomicidade no banco configurado para produção. | Depende de #73 e #75; valida garantias que os testes em H2 não demonstram por si sós. |

### Stack sugerida de pull requests

Para manter uma linha única de PRs, a sequência prática é:

`#69 → #70 → #71 → #73 → #31 → #72 → #74 → #75 → #48`

As dependências reais permitem desenvolver #70 e #71 em paralelo após #69, e #72 e #74 em paralelo depois de seus pré-requisitos. A sequência acima apenas lineariza esses ramos para uma stack única. A antiga [#49 — validar transições e efeitos dos serviços adicionais](https://github.com/Apolos7/oficina-tech-challenge/issues/49) foi concluída após a decisão e incorporação da matriz; não é mais uma etapa de implementação.

## Testes e infraestrutura

Os testes unitários usam `*Test`; os de integração usam `*IT`, executados em `verify` pelo Failsafe. Os testes de integração devem usar H2 em memória e as migrations, sem exigir PostgreSQL local. H2, Surefire/Failsafe e Flyway já estão configurados na `main`. A validação específica de concorrência contra o banco de produção permanece na #48, depois dos fluxos integrados da #75.

## Fora do escopo deste mapa

A implementação geral de auditoria e consulta de histórico segue as tasks de auditoria e a ADR de Envers; a PR #84 é documental e independente desta stack de refatoração. Pagamentos permanecem fora do escopo. Este mapa não reabre decisões já estabelecidas sobre UUID, limites dos agregados, catálogo de Serviços, priorização manual opcional ou ausência de FIFO.
