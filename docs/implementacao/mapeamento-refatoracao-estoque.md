# Mapeamento de refatoração — reserva e reposição de estoque

## Propósito e base da análise

Este documento mapeia o código que precisa acompanhar as definições de reserva imediata, pendências e Pedido de Compra. Não substitui o [modelo de domínio](../ddd/modelo-de-dominio.md), os [requisitos funcionais](../requisitos-funcionais.md) nem o [registro de pontos em aberto](../pontos-abertos.md), e não fixa assinaturas de métodos ou tabelas.

Análise feita em 12/12/2026 sobre `main` no commit `c739f75` e sobre as PRs então abertas: [#65](https://github.com/Apolos7/oficina-tech-challenge/pull/65), [#63](https://github.com/Apolos7/oficina-tech-challenge/pull/63), [#62](https://github.com/Apolos7/oficina-tech-challenge/pull/62) e [#59](https://github.com/Apolos7/oficina-tech-challenge/pull/59).

## Fluxo que o código deve refletir

1. Ao incluir um Item do Serviço, o caso de uso coordena a Ordem de Serviço e o Item de Estoque. Se houver saldo para toda a quantidade necessária, reserva tudo e o item fica `RESERVADO`. Se faltar qualquer quantidade, não faz reserva parcial: o item inteiro fica `PENDENTE` e a pendência fica associada ao Item de Estoque pelo UUID do Item do Serviço.
2. Antes de a OS entrar em **Aguardando aprovação**, um item reservado ou pendente pode ser cancelado. O cancelamento devolve a quantidade reservada ao saldo ou remove a referência da pendência. Ao entrar em Aguardando aprovação, a composição comercial fica congelada; o usuário não pode incluir, alterar ou cancelar individualmente os itens durante a avaliação nem após aprovação. A rejeição cancela os itens ativos como parte do encerramento; o recebimento integral ainda pode mudar `PENDENTE` para `RESERVADO`.
3. Depois da aprovação do orçamento, o estoquista consulta as pendências do Item de Estoque e pode gerar um Pedido de Compra para cada Item do Serviço pendente, na quantidade integral necessária. O Pedido de Compra é a compra efetiva; não passa por aprovação própria, não é rejeitado nem expirado e não tem recebimento parcial.
4. Ao registrar o recebimento integral, o caso de uso atualiza o Item de Estoque e reserva a quantidade para o Item do Serviço de origem. As alterações nas duas raízes são confirmadas na mesma transação.
5. A OS pode iniciar execução com itens pendentes, mas o serviço da OS que depender de um item pendente não pode executar.
6. A rejeição do orçamento finaliza a OS, cancela itens reservados ou pendentes e devolve ao saldo livre as quantidades reservadas. Nenhum Pedido de Compra pode existir para a OS rejeitada, pois pedidos só são gerados depois da aprovação.

`ItemDoServico` já possui UUID próprio e `itemEstoqueId`. O Pedido de Compra referencia o Item do Serviço de origem; a OS não precisa armazenar referência de volta ao Pedido de Compra. O caso de uso coordena as raízes sem permitir que uma altere diretamente o estado interno da outra.

## Código da `main` afetado

| Arquivo | Situação atual | Mudança requerida |
| --- | --- | --- |
| `src/main/java/br/com/fiap/oficina/domain/ItemDoServico.java` | Inicia como `PREVISTO`; reserva e cancelamento só aceitam esse estado. | Remover `PREVISTO`; representar inclusão como `RESERVADO` ou `PENDENTE`; permitir pendente virar reservado após recebimento integral; permitir cancelamento antes de a OS entrar em Aguardando aprovação. |
| `src/main/java/br/com/fiap/oficina/domain/ServicoDaOS.java` | Adiciona itens previstos, só exclui item previsto e cancela apenas itens previstos. | Alterar a criação e cancelamento; garantir pela raiz da OS que um serviço com item pendente não seja executado; bloquear alterações nos itens após a OS entrar em Aguardando aprovação. |
| `src/main/java/br/com/fiap/oficina/domain/OrdemDeServico.java` | Inclui itens sem verificar estoque; `registrarItemReservado` exige orçamento aprovado; rejeição cancela previstos. | Coordenar inclusão imediata e integral ou registro de pendência; permitir cancelamento antes de Aguardando aprovação; congelar os itens nessa transição; na rejeição, cancelar itens ativos e coordenar liberação ou remoção da pendência no estoque. Verificar aprovação antes de permitir geração do Pedido de Compra. |
| `src/main/java/br/com/fiap/oficina/domain/ItemEstoque.java` | Controla entrada, saldo disponível e reserva; não registra liberação, pendências ou compras. | Proteger reserva integral, pendências identificadas por UUID de Item do Serviço, remoção de pendências, Pedidos de Compra integrais gerados após aprovação e recebimento único. |
| `src/test/java/br/com/fiap/oficina/domain/OrdemDeServicoItensTest.java` | Testa `PREVISTO`, reserva após aprovação, exclusão de previsto e rejeição que cancela somente previstos. | Cobrir reserva total ou pendência sem reserva parcial; cancelamento antes de Aguardando aprovação; bloqueio após esse status; rejeição que libera reserva e remove pendências; bloqueio de serviços dependentes de item pendente. |
| `src/test/java/br/com/fiap/oficina/domain/ItemEstoqueTest.java` | Testa entradas e reservas de saldo, mas não o fluxo de pendências ou compras. | Cobrir reserva integral, pendências, remoção de pendência, geração integral após aprovação, proibição antes da aprovação e recebimento que reserva o item de origem. |

Não há ainda caso de uso, porta ou adaptador de persistência para coordenar OS e estoque na `main`. Será necessário implementá-los para incluir e cancelar itens, gerar Pedido de Compra somente após aprovação, registrar recebimento e rejeitar orçamento. A mesma transação de aplicação deve abranger as operações necessárias nas duas raízes; as garantias de concorrência e idempotência permanecem itens de implementação e teste.

## PRs abertas na data da análise

| PR | Conteúdo | Efeito neste refactor |
| --- | --- | --- |
| [#65 — cadastro de veículos](https://github.com/Apolos7/oficina-tech-challenge/pull/65) | Estende Cliente, adiciona persistência de veículos e migration; também toca o modelo de domínio. | Não muda o fluxo de estoque. Como altera `docs/ddd/modelo-de-dominio.md`, integrar as edições de veículos e estoque ao atualizar a branch ou resolver conflito documental. |
| [#63 — H2 em memória](https://github.com/Apolos7/oficina-tech-challenge/pull/63) | Configura H2 para testes, adapta testes de integração e está empilhada sobre #62. | Não muda o domínio de estoque. Novos testes de integração devem usar H2; migrations e SQL de estoque precisam permanecer compatíveis com a configuração de teste, sem exigir PostgreSQL local. |
| [#62 — persistência do catálogo de serviços](https://github.com/Apolos7/oficina-tech-challenge/pull/62) | Implementa CRUD de Serviço, persistência PostgreSQL e migration; atualiza requisitos e modelo. | Não implementa OS ou estoque. A PR também edita `docs/ddd/modelo-de-dominio.md` e `docs/requisitos-funcionais.md`, então preservar essas alterações ao integrar a revisão documental. A referência `servicoId` usada pela OS continua válida. |
| [#59 — separar testes unitários e de integração](https://github.com/Apolos7/oficina-tech-challenge/pull/59) | Configura Surefire/Failsafe e convenções `*Test`/`*IT`. | Não muda regras de domínio. Os novos testes devem seguir os sufixos e fases definidos por essa PR se ela for incorporada. |

As PRs abertas não implementam os novos comportamentos de estoque. Não é necessário alterar nelas código de estoque; as alterações de documentação no modelo e nos requisitos podem exigir rebase ou resolução de conflito ao serem integradas.

## Sequência sugerida para a futura implementação

1. Refatorar os invariantes de `ItemDoServico`, `ServicoDaOS`, `OrdemDeServico` e `ItemEstoque`, com testes unitários de comportamento.
2. Definir e implementar os casos de uso e portas que coordenam inclusão, cancelamento, pendência, compra pós-aprovação, recebimento e rejeição, com rollback atômico das raízes.
3. Persistir as pendências e os pedidos com referência ao UUID do Item do Serviço, incluindo migrations e restrições que evitem pedidos duplicados e impeçam geração antes da aprovação do orçamento.
4. Adicionar testes de integração para cancelamento antes e bloqueio após Aguardando aprovação, pedido antes e depois da aprovação, recebimento integral, concorrência e rejeição sem pedido de compra.
5. Revisar os contratos de API e modelos de leitura para expor pendências e pedidos sem introduzir operações de domínio fora de suas raízes.

## Fora do escopo deste mapa

O documento não reabre as decisões sobre catálogo de Serviço, identidade UUID, limites dos agregados Cliente e Ordem de Serviço, fluxo de reparos adicionais, status principais da OS ou ausência de prioridade FIFO.
