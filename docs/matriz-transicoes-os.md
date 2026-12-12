# Matriz de transições da Ordem de Serviço

Esta matriz descreve o fluxo principal da Ordem de Serviço (OS) a partir dos requisitos e do Event Storming. A matriz completa e os casos em aberto ainda precisam ser validados pelo time.

Consulte o [modelo de domínio](ddd/modelo-de-dominio.md), os [requisitos funcionais](requisitos-funcionais.md) e os [pontos em aberto](pontos-abertos.md).

## Fluxo principal

`Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue`

| Origem | Destino | Ação de negócio | Ator | Condições |
| --- | --- | --- | --- | --- |
| Recebida | Em diagnóstico | Iniciar diagnóstico. | Mecânico | OS recebida. |
| Em diagnóstico | Aguardando aprovação | Registrar a OS como aguardando aprovação. | Não especificado. | Orçamento gerado e disponível para decisão do cliente. |
| Aguardando aprovação | Em execução | Iniciar execução. | Mecânico | Orçamento aprovado pelo cliente. A OS pode ter itens pendentes; serviços que dependam deles não podem ser executados até a reserva. |
| Aguardando aprovação | Finalizada | Rejeitar orçamento e encerrar a OS. | Cliente | Orçamento rejeitado; itens reservados ou pendentes são cancelados e preservados para rastreio. Quantidades reservadas retornam ao saldo livre. Não há Pedidos de Compra, pois sua geração só é permitida após a aprovação. |
| Em execução | Finalizada | Finalizar OS. | Mecânico | Serviços autorizados concluídos. |
| Finalizada | Entregue | Registrar entrega. | Atendente | Informar o número da OS e identificar o cliente. |

O recebimento formaliza a OS e aciona a geração de seu número único em formato UUID. A aprovação é uma decisão do cliente que permite iniciar a execução; ela é distinta da ação de iniciar a execução. Após a aprovação, o estoquista pode gerar Pedidos de Compra para os itens pendentes. A OS pode estar **Em execução** enquanto aguarda recebimento de itens pendentes, mas um Serviço da OS que dependa de item ainda pendente permanece bloqueado. Ao entrar em **Aguardando aprovação**, a composição comercial fica congelada: o usuário não pode incluir, alterar nem cancelar individualmente os itens do orçamento. A rejeição cancela os itens ativos como parte do encerramento; o recebimento pode mudar um item pendente para reservado. O Event Storming relaciona a priorização da OS à execução, mas ainda é necessário confirmar se ela é obrigatória em todos os casos. A entrega ocorre após a finalização.

## Reserva e pendências dos itens

Esta matriz cobre os status da OS; o ciclo do Item do Serviço é independente. Na inclusão, o item fica `RESERVADO` se o Item de Estoque tiver saldo para toda a quantidade ou `PENDENTE` dentro da OS se não tiver; não há reserva parcial. O agregado Item de Estoque mantém uma pendência que referencia o UUID do Item do Serviço. Antes de a OS entrar em **Aguardando aprovação**, um item reservado ou pendente pode ser cancelado: a reserva volta ao saldo livre ou a referência da pendência é removida. A partir desse status, o usuário não pode incluir, alterar ou cancelar individualmente os itens do orçamento; a rejeição cancela os itens ativos como parte do encerramento, e o recebimento ainda pode mudar `PENDENTE` para `RESERVADO`. Após a aprovação do orçamento, o estoquista pode gerar um Pedido de Compra para cada Item do Serviço pendente; o pedido representa a compra efetiva e atende à quantidade integral. No recebimento integral, o estoque e a reserva para o Item do Serviço de origem são atualizados na mesma transação. A rejeição ocorre antes da geração de Pedidos de Compra.

## Pendências de validação

- Confirmar se a priorização pelo atendente é obrigatória antes do início da execução de toda OS aprovada.
- Definir o fluxo de reparos adicionais, incluindo autorização e efeitos sobre o status da OS e as peças necessárias. O valor proposto fica no reparo e não altera o orçamento original.
- Definir a relação da situação **em análise**, registrada no Event Storming, com os seis status exigidos e as transições de retorno.
- Validar a matriz completa com o time, incluindo transições não descritas no fluxo principal.
