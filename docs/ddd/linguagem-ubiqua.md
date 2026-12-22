# Linguagem Ubíqua — Sistema de Gestão de Oficina Mecânica

## Propósito

Esta linguagem ubíqua estabelece os termos que devem ser usados de forma consistente nas conversas do time, regras de negócio, documentação, APIs e código do Sistema de Gestão de Oficina Mecânica. Ela considera os requisitos funcionais e o [quadro de Event Storming exportado](event-storming-final.png). O quadro deve ser mantido alinhado às definições atuais do modelo de domínio.

O termo preferencial deve ser adotado tanto no singular quanto no plural, evitando sinônimos que possam alterar o significado do domínio.

## Glossário do domínio

| Termo | Definição | Não usar como sinônimo |
| --- | --- | --- |
| **Oficina** | Estabelecimento que recebe veículos e executa serviços de manutenção e reparo. | Loja, assistência. |
| **Cliente** | Pessoa física ou jurídica identificada por CPF ou CNPJ, responsável pelo veículo e pela decisão sobre o orçamento. Acessa as operações destinadas a ele por uma Conta vinculada. | Usuário, consumidor. |
| **Conta** | Credencial de acesso identificada por `nomeUsuario`, com papéis e escopos. Uma Conta com papel `CLIENTE` referencia o Cliente autorizado; a Conta e o Cliente são conceitos distintos. Toda Conta exige troca da senha inicial antes de outras operações. | Cliente. |
| **CPF/CNPJ** | Documento usado para identificar o cliente, sujeito à política de validação de CPF/CNPJ. | Documento sem validação. |
| **Veículo** | Bem atendido pela oficina, identificado pela placa e associado a um cliente. Contém, no mínimo, placa, marca, modelo e ano. | Carro, automóvel. |
| **Placa** | Identificador do veículo nos formatos tradicional (`LLLNNNN`) ou Mercosul (`LLLNLNN`). | Código do veículo. |
| **Ordem de Serviço (OS)** | Registro do atendimento de um veículo, desde o recebimento até a entrega. Centraliza cliente, veículo, itens, orçamento, status e histórico. | Pedido, chamado, atendimento. |
| **Número da OS** | Identificador único em formato UUID, gerado ao registrar a OS como recebida. | Identificador provisório da OS. |
| **Priorização da OS** | Ordenação manual e opcional de OS aprovadas pelo atendente, conforme decisões externas ao sistema. O sistema não calcula critérios ou pontuações, e priorizar não condiciona o início da execução. | Status da OS, priorização automática. |
| **Serviço solicitado** | Serviço relatado pelo cliente e incluído na OS enquanto ela está **Recebida**, antes do diagnóstico. | Serviço adicional, serviço executado. |
| **Serviço** | Atividade oferecida pela oficina e cadastrada no catálogo para compor o orçamento. Não é definido como agregado. | Peça, insumo. |
| **Serviço da OS** | Serviço incluído em uma ordem, com os dados e preço aplicados ao atendimento; pertence ao agregado Ordem de Serviço. Indica se é adicional e sua situação orçamentária: `PENDENTE`, `APROVADO` ou `RECUSADO`; seu início e sua conclusão de execução também podem ser comunicados ao cliente. | Cadastro do serviço. |
| **Item do serviço** | Peça ou insumo necessário a um serviço da OS, com identificador UUID próprio, referência ao item de estoque, quantidade e estado no atendimento. Na inclusão fica reservado se houver saldo para a quantidade total ou pendente se não houver; nunca há reserva parcial. | Item de estoque. |
| **Item do serviço cancelado** | Item reservado ou pendente que permanece na OS para rastreio. Durante cada diagnóstico, antes de enviar o orçamento da rodada atual, o usuário pode cancelá-lo se estiver ligado a um Serviço da OS ainda não aprovado. O sistema também cancela itens quando o orçamento inicial é rejeitado ou quando um Serviço da OS adicional é recusado. Uma reserva cancelada retorna ao saldo livre; uma pendência cancelada deixa de ser atendida pela OS. | Item excluído por erro de cadastro. |
| **Peça** | Item físico de estoque que pode compor e ser consumido na execução de uma OS. | Serviço. |
| **Insumo** | Material consumível necessário para executar um serviço. Segue as mesmas regras de disponibilidade e reserva de uma peça. | Serviço. |
| **Estoque** | Controle das quantidades disponíveis, reservadas, pendentes e utilizadas de peças e insumos. Cada Item de Estoque permite consultar suas pendências. | Catálogo. |
| **Reserva de estoque** | Destinação imediata de uma quantidade disponível para um Item do Serviço; ela deixa de estar disponível para outras OS. | Baixa, consumo. |
| **Pendência de estoque** | Registro persistente de um Item do Serviço que não pôde ser reservado na inclusão por falta de saldo. É associado ao Item de Estoque e identificado pelo UUID do Item do Serviço. | Reserva. |
| **Pedido de compra** | Entidade com UUID próprio, gerada pelo estoquista somente quando o `ServicoDaOS` de origem está `APROVADO`. Formaliza a compra efetiva para atender integralmente um único Item do Serviço pendente. Não passa por aprovação própria, não é rejeitado ou expirado e não tem recebimento parcial. | Solicitação de compra, aprovação. |
| **Recebimento de itens** | Registro pelo estoquista do recebimento integral de um Pedido de Compra. Atualiza o saldo e reserva a quantidade para o Item do Serviço de origem na mesma transação. | Aprovação de compra, reserva parcial. |
| **Orçamento** | Composição dos serviços, peças e insumos ativos da OS. O total aprovado e o total pendente são calculados a partir da situação orçamentária dos Serviços da OS; recusados são excluídos. Não se mantém um total histórico inicial ou acumulado separado no domínio. | Pagamento. |
| **Aprovação do orçamento** | Decisão do cliente. Na aprovação inicial, todos os Serviços da OS ativos enviados são aprovados; em ciclos posteriores, a decisão de cada Serviço da OS adicional é individual. O valor aprovado é recalculado a partir desses serviços. | Priorização, pagamento. |
| **Rejeição do orçamento inicial** | Decisão do cliente que finaliza a OS e cancela os serviços e itens ainda ativos. | Recusa de um reparo adicional. |
| **Situação orçamentária do Serviço da OS** | Estado da decisão para cada serviço: `PENDENTE`, `APROVADO` ou `RECUSADO`. Um serviço recusado é cancelado da OS e não integra o orçamento aprovado nem o pendente. | Estado de estoque do Item do Serviço. |
| **Reparo adicional** | `ServicoDaOS` com indicador de adicional, incluído durante o diagnóstico depois que os serviços solicitados pelo cliente foram registrados na OS recebida. Referencia um Serviço do catálogo e possui descrição, preço aplicado, itens necessários e situação orçamentária próprios. | Entidade separada, Serviço do catálogo. |
| **Diagnóstico** | Etapa iniciada por ação do mecânico para avaliar a OS e incluir serviços e itens necessários. Pode ocorrer após o recebimento inicial ou ser retomada durante a execução quando uma nova necessidade for identificada. | Execução. |
| **Execução** | Etapa em que o mecânico realiza os serviços autorizados e registra o uso efetivo dos itens reservados. | Diagnóstico. |
| **Entrega** | Ato de devolver o veículo ao cliente identificado, após a finalização da OS. | Finalização. |
| **Histórico da OS** | Consulta de fatos relacionados a uma OS a partir dos dados transacionais, dos registros de auditoria e dos logs da aplicação, com estratégia de auditoria ainda a definir. Os fatos de negócio apresentados e a forma de consulta ainda precisam ser definidos. | Status atual. |
| **Notificação** | Evento enviado ao Cliente por SSE quando muda o status de uma OS, um Serviço da OS é incluído, recebe uma decisão, inicia ou conclui sua execução. O cliente recebe eventos novos das próprias OS enquanto estiver conectado; a consulta por API apresenta o estado atual. | Alteração de status isolada, mensagem para outro cliente. |

## Ciclo de vida da Ordem de Serviço

Os nomes abaixo representam os seis status exigidos para o fluxo principal. As transições devem ocorrer por ações de negócio, conforme as condições descritas na matriz de transições.

| Status | Significado | Ação que o estabelece |
| --- | --- | --- |
| **Recebida** | A OS foi formalizada e o veículo foi recebido pela oficina; o recebimento aciona a geração do número. | Registrar recebimento da OS. |
| **Em diagnóstico** | O mecânico avalia a OS e registra os serviços e itens necessários. Pode ser iniciado após o recebimento ou retomado durante a execução para tratar uma nova necessidade. | Iniciar diagnóstico ou diagnóstico adicional. |
| **Aguardando aprovação** | O orçamento da rodada atual foi enviado e aguarda a decisão do cliente. | Enviar orçamento. |
| **Em execução** | A oficina executa serviços aprovados e retoma o trabalho após as decisões de um orçamento adicional. | Iniciar ou retomar execução. |
| **Finalizada** | Os serviços autorizados foram concluídos ou o orçamento foi rejeitado e a OS encerrada. | Finalizar OS. |
| **Entregue** | O veículo foi entregue ao cliente identificado. | Registrar entrega. |

Fluxo mínimo: `Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue`.

O fluxo associa a execução à aprovação do orçamento e a entrega à finalização, ao número da OS e à identificação do cliente. A OS pode iniciar execução mesmo com itens pendentes, mas cada Serviço da OS que dependa deles fica impedido de executar até que os itens sejam reservados. Se uma nova necessidade surgir durante a execução, o mecânico inicia novo diagnóstico; após registrar os serviços adicionais, envia o orçamento atualizado e a OS retorna a **Aguardando aprovação**. A recusa de um adicional cancela somente esse Serviço da OS e seus itens, sem finalizar a ordem; resolvidas as decisões, a OS retorna a **Em execução**. Rejeitar o orçamento inicial finaliza a OS e cancela seus itens reservados ou pendentes, preservando-os para rastreio; as reservas voltam ao estoque livre.

## Atores e responsabilidades

| Ator | Vocabulário e responsabilidades no domínio |
| --- | --- |
| **Atendente** | Identifica ou cadastra cliente e veículo; cria, recebe, prioriza e entrega a OS. |
| **Mecânico** | Registra diagnóstico; inclui itens e serviços; executa e finaliza a OS; identifica reparos adicionais. |
| **Estoquista** | Controla estoque, registra pendências, gera pedidos de compra e registra recebimentos. |
| **Cliente** | Autentica-se por uma Conta vinculada, consulta as próprias OS, avalia orçamentos, autoriza reparos adicionais, recebe notificações de OS e Serviços da OS e retira o veículo. |

## Contexto delimitado

O modelo atual adota um único contexto, **Gestão da Oficina**, com os agregados Cliente, Ordem de Serviço e Item de Estoque. Atendimento, catálogo, orçamento, notificações e indicadores são responsabilidades do contexto, não necessariamente contextos independentes. Consulte o [modelo de domínio](modelo-de-dominio.md) para seus limites.

## Regras expressas pelo vocabulário

- **CPF/CNPJ** e **placa** são buscados nas respectivas bases antes da validação. Se não forem encontrados, CPF/CNPJ passa pela validação de Módulo 11 e placa pela validação de formato; valores inválidos impedem o cadastro.
- **Contato do cliente:** e-mail é obrigatório e telefone é opcional. Quando informado, o telefone deve conter exatamente 11 dígitos, sem pontuação.
- Um cliente pode ter vários veículos; cada veículo pertence a um único cliente. Cada OS possui exatamente um cliente e um veículo vinculado a ele; o **número da OS** é único em formato UUID e gerado no recebimento.
- A inclusão de uma peça ou insumo na OS tenta reservar imediatamente toda a quantidade necessária; se o saldo não cobrir a quantidade total, nada é reservado e o Item do Serviço fica **pendente**.
- Durante cada diagnóstico, antes de enviar o orçamento da rodada atual, o usuário pode cancelar um Item do Serviço reservado ou pendente ligado a um serviço ainda não aprovado. O cancelamento libera a quantidade reservada ou remove a referência da pendência no Item de Estoque. A composição enviada fica congelada enquanto aguarda decisão. Após aprovação, os serviços e itens aprovados não podem ser alterados; uma nova necessidade exige outro diagnóstico e a inclusão de Serviço da OS adicional. A recusa do orçamento inicial cancela os itens ativos como parte do encerramento da OS; a recusa de um adicional cancela somente esse serviço e seus itens. O recebimento integral de um Pedido de Compra pode mudar `PENDENTE` para `RESERVADO`.
- O estoquista pode gerar um Pedido de Compra integral para um Item do Serviço pendente somente quando o Serviço da OS de origem estiver `APROVADO`. O recebimento integral destina a quantidade à OS de origem na mesma transação.
- Um item indisponível é uma **pendência de estoque**, nunca uma reserva. A OS pode iniciar execução com pendências, mas o Serviço da OS que depende de um item pendente não pode ser executado.
- A rejeição do orçamento inicial finaliza a OS e cancela seus itens reservados ou pendentes. Quantidades já reservadas voltam ao saldo livre. Seus Serviços da OS não foram aprovados, portanto não há Item do Serviço elegível para gerar Pedido de Compra.
- Um **reparo adicional** é um `ServicoDaOS` incluído durante o diagnóstico, depois dos serviços solicitados pelo cliente. Começa com situação `PENDENTE`; aprovação muda para `APROVADO` e inclui seu valor no total aprovado, enquanto recusa muda para `RECUSADO` e cancela o serviço e seus itens.
- O **orçamento aprovado** soma os Serviços da OS ativos com situação `APROVADO`; o valor pendente soma os ativos `PENDENTE`; `RECUSADO` é excluído. Pagamento está fora do escopo.
- Uma pendência de estoque de um Serviço da OS adicional somente pode gerar Pedido de Compra quando o próprio serviço estiver aprovado. A recusa libera reservas ou remove pendências ligadas ao adicional.
- O **histórico da OS** considera dados transacionais, registros de auditoria e logs da aplicação, com estratégia de auditoria ainda a definir; complementa o status atual. Os fatos de negócio apresentados e a forma de consulta ainda precisam ser definidos.

### Pendências de validação

Consulte [Pontos em aberto](../pontos-abertos.md) para a lista consolidada e os documentos relacionados.

- Detalhar os fatos de negócio disponíveis no histórico e sua consulta a partir dos dados transacionais, revisões de auditoria e logs da aplicação.

## Eventos de domínio

Eventos devem ser nomeados no passado, pois representam fatos já ocorridos. Os exemplos abaixo normalizam nomes do Event Storming para código; não são contratos de implementação:

- `OrdemDeServicoCadastrada`
- `OrdemDeServicoRecebida`
- `NumeroDaOrdemDeServicoGerado`
- `OrdemDeServicoRegistradaEmDiagnostico`
- `PecasEInsumosReservados`
- `PendenciaDeEstoqueRegistrada`
- `PedidoDeCompraGerado`
- `PedidoDeCompraRecebido`
- `OrcamentoGerado`
- `OrcamentoAprovado`
- `OrcamentoRejeitado`
- `ServicosAdicionaisRegistrados`
- `OrcamentoEnviadoParaAprovacao`
- `ServicoAdicionalAprovado`
- `ServicoAdicionalRecusado`
- `ServicosExecutados`
- `EstoqueAtualizadoAposUso`
- `OrdemDeServicoFinalizada`
- `VeiculoEntregue`

## Convenções para a implementação

- Use os termos deste documento em nomes de classes, métodos, rotas, mensagens e testes. Exemplo: `OrdemDeServico`, e não `Chamado` ou `Pedido`.
- Preserve os nomes de status definidos aqui em enumerações e contratos de API. Caso a API use valores técnicos, documente o mapeamento explicitamente.
- Prefira comandos no imperativo, como `RegistrarRecebimentoDaOs`, `GerarOrcamento` e `AprovarOrcamento`.
- Diferencie um **Serviço** do catálogo, um **ServicoDaOS** solicitado pelo cliente, um **ServicoDaOS** adicional e um serviço executado. Reparo adicional não é entidade separada: é um `ServicoDaOS` com indicador de adicional e situação orçamentária própria.
- Trate **peça** e **insumo** como categorias de item de estoque, mas não os chame genericamente de serviço.
- Ao introduzir um novo termo, registre sua definição neste documento antes de adotá-lo em mais de um contexto.

## Relação com a documentação DDD

Esta linguagem deve permanecer alinhada ao Event Storming, aos diagramas de agregados e aos contratos da API. Quando uma regra ou evento mudar, a atualização deve considerar, no mínimo:

1. este glossário;
2. o diagrama event storming e o quadro de origem;
3. os requisitos funcionais e regras de negócio;
4. a implementação e seus testes.
