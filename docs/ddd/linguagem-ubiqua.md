# Linguagem Ubíqua — Sistema de Gestão de Oficina Mecânica

## Propósito

Esta linguagem ubíqua estabelece os termos que devem ser usados de forma consistente nas conversas do time, regras de negócio, documentação, APIs e código do Sistema de Gestão de Oficina Mecânica. Ela considera os requisitos funcionais e o [quadro de Event Storming exportado](event-storming-final.png). O quadro deve ser mantido alinhado às definições atuais do modelo de domínio.

O termo preferencial deve ser adotado tanto no singular quanto no plural, evitando sinônimos que possam alterar o significado do domínio.

## Glossário do domínio

| Termo | Definição | Não usar como sinônimo |
| --- | --- | --- |
| **Oficina** | Estabelecimento que recebe veículos e executa serviços de manutenção e reparo. | Loja, assistência. |
| **Cliente** | Pessoa física ou jurídica identificada por CPF ou CNPJ, responsável pelo veículo e pela decisão sobre o orçamento. | Usuário, consumidor. |
| **CPF/CNPJ** | Documento usado para identificar o cliente, sujeito à política de validação de CPF/CNPJ. | Documento sem validação. |
| **Veículo** | Bem atendido pela oficina, identificado pela placa e associado a um cliente. Contém, no mínimo, placa, marca, modelo e ano. | Carro, automóvel. |
| **Placa** | Identificador do veículo nos formatos tradicional (`LLLNNNN`) ou Mercosul (`LLLNLNN`). | Código do veículo. |
| **Ordem de Serviço (OS)** | Registro do atendimento de um veículo, desde o recebimento até a entrega. Centraliza cliente, veículo, itens, orçamento, status e histórico. | Pedido, chamado, atendimento. |
| **Número da OS** | Identificador único em formato UUID, gerado ao registrar a OS como recebida. | Identificador provisório da OS. |
| **Serviço solicitado** | Serviço inicialmente relatado pelo cliente ou incluído antes do diagnóstico. | Serviço executado. |
| **Serviço** | Atividade oferecida pela oficina e cadastrada no catálogo para compor o orçamento. Não é definido como agregado. | Peça, insumo. |
| **Serviço da OS** | Serviço incluído em uma ordem, com os dados e preço aplicados ao atendimento; pertence ao agregado Ordem de Serviço. | Cadastro do serviço. |
| **Item do serviço** | Peça ou insumo necessário a um serviço da OS, identificado pelo item de estoque, quantidade e estado no atendimento. | Item de estoque. |
| **Item do serviço cancelado** | Item previsto que permanece na OS para registrar que não será utilizado após a rejeição do orçamento. A exclusão por erro só é permitida para item previsto antes da aprovação do orçamento. | Item excluído por erro de cadastro. |
| **Peça** | Item físico de estoque que pode compor e ser consumido na execução de uma OS. | Serviço. |
| **Insumo** | Material consumível necessário para executar um serviço. Segue as mesmas regras de disponibilidade e reserva de uma peça. | Serviço. |
| **Estoque** | Controle das quantidades disponíveis, reservadas, pendentes e utilizadas de peças e insumos. | Catálogo. |
| **Reserva de estoque** | Bloqueio de uma quantidade disponível para uma OS específica; ela deixa de estar disponível para outras OS. | Baixa, consumo. |
| **Pendência de estoque** | Registro de item necessário para uma OS que não possui quantidade disponível. | Reserva. |
| **Pedido de compra** | Solicitação de reposição gerada pelo estoquista para atender itens pendentes. | Recebimento. |
| **Recebimento de itens** | Entrada de peças ou insumos no estoque, que pode atualizar pendências de OS. | Reserva, uso. |
| **Orçamento** | Composição de serviços, peças e insumos de uma OS em um momento específico, com o respectivo valor. | Cobrança, pagamento. |
| **Aprovação do orçamento** | Decisão explícita do cliente que permite a execução da OS conforme o orçamento aprovado. | Priorização. |
| **Rejeição do orçamento** | Decisão do cliente que impede a execução do orçamento rejeitado. | Cancelamento da OS. |
| **Reparo adicional** | Necessidade identificada após a abertura da OS, vinculada a um Serviço do catálogo e registrada na OS com descrição, valor proposto e decisão do cliente. O valor pertence ao reparo e não altera o orçamento original. | Serviço da OS, serviço extra aprovado. |
| **Diagnóstico** | Etapa em que o mecânico avalia a OS para identificar serviços, peças, insumos e reparos necessários. | Execução. |
| **Execução** | Etapa em que o mecânico realiza os serviços autorizados e registra o uso efetivo dos itens reservados. | Diagnóstico. |
| **Entrega** | Ato de devolver o veículo ao cliente identificado, após a finalização da OS. | Finalização. |
| **Histórico da OS** | Consulta de fatos relacionados a uma OS a partir dos dados transacionais armazenados e dos logs da aplicação; seus detalhes ainda precisam ser definidos. | Status atual. |
| **Notificação** | Comunicação ao cliente sobre marcos da OS, incluindo recebimento, diagnóstico, situação aguardando aprovação, execução, finalização e entrega; canal e integração ainda precisam ser definidos. | Alteração de status. |

## Ciclo de vida da Ordem de Serviço

Os nomes abaixo representam os seis status exigidos para o fluxo principal. As transições devem ocorrer por ações de negócio; a matriz completa ainda precisa ser validada.

| Status | Significado | Ação que o estabelece |
| --- | --- | --- |
| **Recebida** | A OS foi formalizada e o veículo foi recebido pela oficina; o recebimento aciona a geração do número. | Registrar recebimento da OS. |
| **Em diagnóstico** | O mecânico está avaliando as necessidades de manutenção ou reparo. | Iniciar diagnóstico. |
| **Aguardando aprovação** | Um orçamento foi gerado e está disponível para decisão do cliente. | Registrar OS como aguardando aprovação, após gerar o orçamento. |
| **Em execução** | A oficina está executando os serviços de um orçamento aprovado. | Iniciar execução. |
| **Finalizada** | Os serviços autorizados foram concluídos ou o orçamento foi rejeitado e a OS encerrada. | Finalizar OS. |
| **Entregue** | O veículo foi entregue ao cliente identificado. | Registrar entrega. |

Fluxo mínimo: `Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue`.

O fluxo associa a execução à aprovação do orçamento e a entrega à finalização, ao número da OS e à identificação do cliente. A rejeição do orçamento finaliza a OS e cancela seus itens previstos, preservando-os para rastreio. O Event Storming também registra **em análise** quando surgem reparos adicionais; sua relação com os seis status exigidos e as transições de retorno aguardam definição.

## Atores e responsabilidades

| Ator | Vocabulário e responsabilidades no domínio |
| --- | --- |
| **Atendente** | Identifica ou cadastra cliente e veículo; cria, recebe, prioriza e entrega a OS. |
| **Mecânico** | Registra diagnóstico; inclui itens e serviços; executa e finaliza a OS; identifica reparos adicionais. |
| **Estoquista** | Controla estoque, registra pendências, gera pedidos de compra e registra recebimentos. |
| **Cliente** | Consulta o andamento da OS, avalia orçamentos, autoriza reparos adicionais e retira o veículo. |

## Contexto delimitado

O modelo atual adota um único contexto, **Gestão da Oficina**, com os agregados Cliente, Ordem de Serviço e Item de Estoque. Atendimento, catálogo, orçamento, notificações e indicadores são responsabilidades do contexto, não necessariamente contextos independentes. Consulte o [modelo de domínio](modelo-de-dominio.md) para seus limites.

## Regras expressas pelo vocabulário

- **CPF/CNPJ** e **placa** são buscados nas respectivas bases antes da validação. Se não forem encontrados, CPF/CNPJ passa pela validação de Módulo 11 e placa pela validação de formato; valores inválidos impedem o cadastro.
- **Contato do cliente:** e-mail é obrigatório e telefone é opcional. Quando informado, o telefone deve conter exatamente 11 dígitos, sem pontuação.
- Um cliente pode ter vários veículos; cada veículo pertence a um único cliente. Cada OS possui exatamente um cliente e um veículo vinculado a ele; o **número da OS** é único em formato UUID e gerado no recebimento.
- Peças e insumos previstos na OS só podem ser reservados após a aprovação do orçamento e depois utilizados.
- A rejeição do orçamento finaliza a OS e cancela seus itens previstos, sem reserva de estoque nesse fluxo.
- Um item indisponível é uma **pendência de estoque**, nunca uma reserva.
- O **orçamento** espelha os serviços, peças e insumos existentes quando ele é gerado.
- Um **reparo adicional** referencia um Serviço do catálogo e mantém descrição, valor proposto e decisão próprios. Seu valor não compõe nem altera o orçamento original da OS. Somente após autorização pode ser executado e cobrado; os efeitos sobre os status da OS e as peças necessárias precisam ser detalhados.
- O **histórico da OS** é consultado a partir de dados transacionais e logs da aplicação e não substitui o status atual; seus detalhes ainda precisam ser definidos.

### Pendências de validação

Consulte [Pontos em aberto](../pontos-abertos.md) para a lista consolidada e os documentos relacionados.

- Definir o tratamento do item e da OS se o orçamento for aprovado sem estoque suficiente para reserva e como atender pendências após reposição.
- Detalhar os fatos disponíveis no histórico e sua consulta a partir dos dados transacionais e logs.

## Eventos de domínio

Eventos devem ser nomeados no passado, pois representam fatos já ocorridos. Os exemplos abaixo normalizam nomes do Event Storming para código; não são contratos de implementação:

- `OrdemDeServicoCadastrada`
- `OrdemDeServicoRecebida`
- `NumeroDaOrdemDeServicoGerado`
- `OrdemDeServicoRegistradaEmDiagnostico`
- `PecasEInsumosReservados`
- `PendenciaDeEstoqueRegistrada`
- `OrcamentoGerado`
- `OrcamentoAprovado`
- `OrcamentoRejeitado`
- `ServicosAdicionaisRegistrados`
- `OrdemDeServicoRegistradaEmAnalise`
- `ServicosExecutados`
- `EstoqueAtualizadoAposUso`
- `OrdemDeServicoFinalizada`
- `VeiculoEntregue`

## Convenções para a implementação

- Use os termos deste documento em nomes de classes, métodos, rotas, mensagens e testes. Exemplo: `OrdemDeServico`, e não `Chamado` ou `Pedido`.
- Preserve os nomes de status definidos aqui em enumerações e contratos de API. Caso a API use valores técnicos, documente o mapeamento explicitamente.
- Prefira comandos no imperativo, como `RegistrarRecebimentoDaOs`, `GerarOrcamento` e `AprovarOrcamento`.
- Diferencie um **Serviço** do catálogo, um **ServicoDaOS**, um serviço solicitado e um serviço executado. Um reparo adicional referencia um Serviço do catálogo, mas não se torna automaticamente um `ServicoDaOS`.
- Trate **peça** e **insumo** como categorias de item de estoque, mas não os chame genericamente de serviço.
- Ao introduzir um novo termo, registre sua definição neste documento antes de adotá-lo em mais de um contexto.

## Relação com a documentação DDD

Esta linguagem deve permanecer alinhada ao Event Storming, aos diagramas de agregados e aos contratos da API. Quando uma regra ou evento mudar, a atualização deve considerar, no mínimo:

1. este glossário;
2. o diagrama event storming e o quadro de origem;
3. os requisitos funcionais e regras de negócio;
4. a implementação e seus testes.
