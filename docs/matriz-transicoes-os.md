# Matriz de transições da Ordem de Serviço

Esta matriz descreve o fluxo da Ordem de Serviço (OS) a partir dos requisitos e do Event Storming. As transições principais e o ciclo de reparos adicionais estão registrados; a matriz completa ainda precisa ser validada pelo time.

Consulte o [modelo de domínio](ddd/modelo-de-dominio.md), os [requisitos funcionais](requisitos-funcionais.md) e os [pontos em aberto](pontos-abertos.md).

## Fluxo principal

`Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue`

| Origem | Destino | Ação de negócio | Ator | Condições |
| --- | --- | --- | --- | --- |
| Recebida | Em diagnóstico | Iniciar diagnóstico. | Mecânico | OS recebida. |
| Em diagnóstico | Aguardando aprovação | Enviar o orçamento da rodada atual. | Mecânico | A composição atual foi registrada e disponibilizada ao cliente. |
| Aguardando aprovação | Em execução | Iniciar execução. | Mecânico | Orçamento aprovado pelo cliente. A OS pode ter itens pendentes; serviços que dependam deles não podem ser executados até a reserva. |
| Aguardando aprovação | Finalizada | Rejeitar o orçamento inicial e encerrar a OS. | Cliente | Itens reservados ou pendentes são cancelados e preservados para rastreio. Quantidades reservadas retornam ao saldo livre. Como nenhum Serviço da OS foi aprovado, não há Item do Serviço elegível para gerar Pedido de Compra. |
| Em execução | Em diagnóstico | Iniciar diagnóstico adicional. | Mecânico | Identificada nova necessidade durante a execução. Os serviços adicionais são incluídos antes do reenvio do orçamento. |
| Aguardando aprovação | Em execução | Decidir serviços adicionais. | Cliente | Cada serviço adicional pendente passa a aprovado ou recusado; os recusados são cancelados, e os aprovados podem seguir para execução. A recusa de um adicional não finaliza a OS. |
| Em execução | Finalizada | Finalizar OS. | Mecânico | Serviços autorizados concluídos. |
| Finalizada | Entregue | Registrar entrega. | Atendente | Informar o número da OS e identificar o cliente. |

O recebimento formaliza a OS e aciona a geração de seu número único em formato UUID. A aprovação inicial permite iniciar a execução e marca como aprovados todos os serviços ativos enviados no orçamento. Durante a execução, o mecânico pode iniciar novo diagnóstico quando identificar outra necessidade. Cada serviço descoberto nessa etapa é um `ServicoDaOS` adicional, iniciado como `PENDENTE`; após as inclusões, o mecânico envia o orçamento atualizado e a OS volta a **Aguardando aprovação**. O cliente decide cada adicional: os aprovados integram o valor aprovado atual; os recusados ficam `RECUSADO`, são cancelados junto com seus itens de estoque e não encerram a OS. Quando a decisão dos adicionais termina, a OS retorna a **Em execução**. A recusa do orçamento inicial continua finalizando a OS e cancelando seus itens ativos. A geração de Pedido de Compra para uma pendência de estoque exige que o `ServicoDaOS` de origem esteja aprovado; uma aprovação anterior da OS não autoriza a compra de itens ligados a um adicional ainda pendente. Ao entrar em **Aguardando aprovação**, a composição enviada fica congelada. O Event Storming relaciona a priorização da OS à execução, mas ainda é necessário confirmar se ela é obrigatória em todos os casos. A entrega ocorre após a finalização.

## Reserva e pendências dos itens

Esta matriz cobre os status da OS; o ciclo do Item do Serviço é independente. Na inclusão, o item fica `RESERVADO` se o Item de Estoque tiver saldo para toda a quantidade ou `PENDENTE` dentro da OS se não tiver; não há reserva parcial. O agregado Item de Estoque mantém uma pendência que referencia o UUID do Item do Serviço. Durante cada diagnóstico, antes de enviar o orçamento da rodada atual, um item ligado a um Serviço da OS ainda não aprovado pode ser cancelado: a reserva volta ao saldo livre ou a referência da pendência é removida. Durante a avaliação, a composição enviada fica congelada. Se o cliente recusar um serviço adicional, os itens ligados a ele são cancelados: reservas retornam ao saldo ou pendências são removidas. Uma pendência só pode originar Pedido de Compra quando o serviço da OS de origem estiver aprovado, e o pedido atende a quantidade integral. No recebimento integral, o estoque e a reserva para o Item do Serviço de origem são atualizados na mesma transação.

## Pendências de validação

- Confirmar se a priorização pelo atendente é obrigatória antes do início da execução de toda OS aprovada.
- Validar a matriz completa com o time, incluindo transições não descritas no fluxo principal.
