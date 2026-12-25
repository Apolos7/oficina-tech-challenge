# Vínculos que impedem a exclusão de itens de estoque

Este inventário considera as migrations e os caminhos de escrita existentes para `item_estoque`. A exclusão é permitida somente quando não há saldo disponível, pendências, pedidos ou itens de serviço associados. O saldo positivo também bloqueia a exclusão, mesmo sem vínculo com uma OS. Não há exclusão em cascata ou desativação.

| Referência ou estado | Quando impede a exclusão | Proteção existente |
| --- | --- | --- |
| Saldo disponível | Qualquer quantidade positiva | `ItemEstoque.podeSerExcluido()` valida o saldo após bloqueio do item. |
| `item_do_servico.item_estoque_id` | Todos os estados: `PENDENTE`, `RESERVADO`, `UTILIZADO` e `CANCELADO` | O `DELETE` verifica a ausência de itens de serviço; a chave estrangeira também impede órfãos. O item cancelado permanece na OS para rastreio. |
| `pendencia_estoque.item_estoque_id` | Enquanto existir pendência | A raiz verifica a coleção de pendências. Há chave estrangeira ao estoque e chave composta que exige correspondência com o mesmo item de serviço. |
| `pedido_compra.item_estoque_id` | Enquanto existir pedido, aguardando recebimento ou recebido | A raiz verifica a coleção de pedidos. Há chave estrangeira ao estoque e chave composta que exige correspondência com o mesmo item de serviço. |

Pendências e pedidos atuais também exigem um `item_do_servico` associado ao mesmo item de estoque. Quando uma pendência é removida por cancelamento ou recebimento, o item do serviço permanece na OS; portanto, sua existência continua bloqueando a exclusão. Um pedido recebido também permanece registrado. A consulta de vínculos por item retorna os itens de serviço, inclusive cancelados; pendências e pedidos são consultados em seus próprios fluxos.

A exclusão carrega o item por `SELECT ... FOR UPDATE` em transação de escrita antes de validar a raiz e executar o `DELETE`. A inclusão de um item de serviço, a entrada de estoque, a geração e o recebimento de pedidos e o consumo também bloqueiam o item de estoque antes de alterá-lo. A inclusão na OS e a exclusão concorrentes são serializadas nesse bloqueio; se a exclusão ocorrer primeiro, a inclusão não encontra o item; se a inclusão ocorrer primeiro, o vínculo impede a exclusão. As chaves estrangeiras são a proteção final contra referências órfãs, inclusive para escritas que não sigam esses casos de uso.

O inventário não identificou outras referências diretas ao item de estoque nas migrations atuais. Ao introduzir uma nova referência, a operação responsável deve preservar a integridade e a política de exclusão deve ser reavaliada. As regras acima descrevem o comportamento atual, sem antecipar decisões sobre vínculos futuros.
