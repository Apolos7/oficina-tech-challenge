# Matriz de transições da Ordem de Serviço

Esta matriz descreve o fluxo principal da Ordem de Serviço (OS) a partir dos requisitos e do Event Storming. A matriz completa e os casos em aberto ainda precisam ser validados pelo time.

Consulte o [modelo de domínio](ddd/modelo-de-dominio.md), os [requisitos funcionais](requisitos-funcionais.md) e os [pontos em aberto](pontos-abertos.md).

## Fluxo principal

`Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue`

| Origem | Destino | Ação de negócio | Ator | Condições |
| --- | --- | --- | --- | --- |
| Recebida | Em diagnóstico | Iniciar diagnóstico. | Mecânico | OS recebida. |
| Em diagnóstico | Aguardando aprovação | Registrar a OS como aguardando aprovação. | Não especificado. | Orçamento gerado e disponível para decisão do cliente. |
| Aguardando aprovação | Em execução | Iniciar execução. | Mecânico | Orçamento aprovado pelo cliente. |
| Aguardando aprovação | Finalizada | Rejeitar orçamento e encerrar a OS. | Cliente | Orçamento rejeitado; itens previstos são cancelados e preservados para rastreio. |
| Em execução | Finalizada | Finalizar OS. | Mecânico | Serviços autorizados concluídos. |
| Finalizada | Entregue | Registrar entrega. | Atendente | Informar o número da OS e identificar o cliente. |

O recebimento formaliza a OS e aciona a geração de seu número único em formato UUID. A aprovação é uma decisão do cliente que permite preparar a execução; ela é distinta da ação de iniciar a execução. O Event Storming relaciona a priorização da OS à execução, mas ainda é necessário confirmar se ela é obrigatória em todos os casos. A entrega ocorre após a finalização.

## Pendências de validação

- Confirmar se a priorização pelo atendente é obrigatória antes do início da execução de toda OS aprovada.
- Definir o fluxo de reparos adicionais, incluindo autorização e efeitos sobre o status da OS e as peças necessárias. O valor proposto fica no reparo e não altera o orçamento original.
- Definir a relação da situação **em análise**, registrada no Event Storming, com os seis status exigidos e as transições de retorno.
- Validar a matriz completa com o time, incluindo transições não descritas no fluxo principal e eventuais condições relacionadas ao estoque.
