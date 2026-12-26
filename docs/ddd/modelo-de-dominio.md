# Modelo de Domínio — Sistema de Gestão de Oficina Mecânica

## Propósito

Este documento registra o modelo de domínio acordado pelo time a partir do Event Storming e da linguagem ubíqua. Ele é a referência para a implementação, os testes e a evolução da documentação DDD.

As operações e os exemplos a seguir descrevem o comportamento desejado em pseudocódigo. Seus nomes são ilustrativos e não definem classes, assinaturas ou estruturas de persistência; eles não representam funcionalidades já implementadas.

## Bounded Context

O sistema possui um único **Bounded Context**: **Gestão da Oficina**. Nele, atendimento ao cliente, execução de serviços e controle de peças e insumos compartilham a mesma linguagem ubíqua e o mesmo modelo de domínio.

## Agregados

### Cliente

`Cliente` é o Aggregate Root responsável pela identificação do cliente, por CPF ou CNPJ, e pelos veículos a ele vinculados.

- Um cliente pode ter vários veículos; cada veículo pertence a um único cliente.
- Veículos são mantidos por meio do agregado Cliente.
- A Ordem de Serviço referencia cliente e veículo somente por seus identificadores.

No cadastro realizado pelo atendente, a aplicação também cria uma Conta com o papel `CLIENTE`, usando `nomeUsuario` e senha inicial, e a vincula ao Cliente. A Conta pertence ao modelo de autenticação e autorização, permanece fora do agregado Cliente e referencia o cliente por identificador. Todas as contas, inclusive as de cliente, devem trocar a senha inicial antes de acessar as demais operações.

**Operações e regras da raiz:** atualizar os dados do cliente e incluir ou atualizar veículos por meio de Cliente. A identificação do cliente usa CPF ou CNPJ válido; o veículo é identificado pela placa e pertence a um único cliente. A raiz controla as alterações dos veículos vinculados. Cadastro e consultas são coordenados por casos de uso; a verificação de duplicidade exige consulta aos dados existentes, pois não é uma regra que uma instância isolada possa garantir.

O cadastro exige e-mail e aceita telefone opcional. Quando informado, o telefone deve conter exatamente 11 dígitos, sem pontuação. Um Cliente criado pelo domínio segue essas mesmas regras. A busca normaliza CPF ou CNPJ nos formatos aceitos antes da consulta, sem validar os dígitos; a validação é feita ao criar um novo cliente.

O e-mail aceita a forma não citada com caracteres ASCII, parte local de até 64 caracteres e domínio com pelo menos dois rótulos; pontos consecutivos ou nas extremidades de componentes não são aceitos. A validação de formato não verifica a existência da caixa postal. A inserção de um novo cliente aceita clientes sem veículos. Veículos são cadastrados posteriormente por meio da raiz Cliente, com placa única no banco e vínculo obrigatório ao cliente.

No cadastro de veículo, Cliente prepara uma inclusão individual a partir de uma cópia do agregado. A porta de persistência recebe essa inclusão, que contém o vínculo e os dados de um único veículo gerados pela raiz. Ela grava somente essa inclusão. Se a gravação falhar, a instância carregada permanece sem alterações; o resultado persistido pode ser consultado pela placa.

Cliente ou veículo pode ser excluído para corrigir, por exemplo, um cadastro indevido, desde que não participe de uma OS nem possua outros vínculos que precisem ser preservados. A exclusão de cliente também é recusada enquanto houver veículos ou conta vinculados; os veículos devem ser excluídos separadamente. A exclusão de veículo ocorre pelo cliente proprietário. Não há exclusão em cascata nem desativação desses cadastros. Nas tabelas atuais, os vínculos impeditivos identificados são veículo→cliente, OS→cliente/veículo e conta→cliente. O cadastro atual cria uma conta vinculada, e ainda não existe operação de remoção dessa conta.

Exemplo de fluxo:

```text
cliente = cadastrarCliente(nome, cpfOuCnpj)
cliente.incluirVeiculo(placa, marca, modelo, ano)
salvar(cliente)
```

### Ordem de Serviço

`OrdemDeServico` é o Aggregate Root central do atendimento de um veículo.

Cada OS está vinculada a exatamente um cliente e um veículo, e o veículo deve estar vinculado ao cliente informado.

Ele controla:

- identificação do cliente e do veículo atendido;
- serviços solicitados ou executados, que existem somente dentro da OS;
- itens de estoque demandados por cada serviço;
- situação orçamentária e execução de cada serviço incluído, inclusive os reparos adicionais;
- orçamento, aprovação ou rejeição;
- status e histórico do atendimento.

Cada `ServicoDaOS` pode possuir zero ou mais `ItemDoServico`. Um Item do Serviço possui identificador UUID próprio, referencia um `ItemEstoque`, informa a quantidade necessária e registra seu estado no atendimento. Ele existe somente dentro da OS e mantém o vínculo rastreável entre serviço, peça ou insumo e quantidade. O próprio `ServicoDaOS` indica se é adicional e sua situação orçamentária: `PENDENTE`, `APROVADO` ou `RECUSADO`.

O Item do Serviço mantém `itemEstoqueId`. Para que o Item de Estoque apresente suas pendências e associe um Pedido de Compra à demanda que o originou, sua pendência e o pedido referenciam o UUID do Item do Serviço. A referência é por identificador; nenhum agregado contém ou altera diretamente a entidade interna de outro agregado. A raiz da OS não mantém referência ao Pedido de Compra.

A OS preserva o preço aplicado no orçamento para fins comerciais e históricos. Isso não substitui o vínculo com o Item de Estoque, que continua sendo usado para reserva e consumo físico.

**Operações e regras da raiz:** registrar os serviços solicitados pelo cliente enquanto a OS está `RECEBIDA`; iniciar diagnóstico; incluir serviços adicionais descobertos durante o diagnóstico; incluir os itens necessários a cada serviço; enviar o orçamento; registrar aprovações e recusas; iniciar ou retomar execução; finalizar a OS. A raiz controla seus componentes e as mudanças de status. Ao incluir um item, o caso de uso coordena a raiz da OS e a raiz do Item de Estoque: o item é incluído como `RESERVADO` se houver saldo para toda a quantidade necessária ou como `PENDENTE` se não houver. Não há reserva parcial: quando o saldo não cobre a quantidade total, o item inteiro fica pendente e o saldo disponível não é reduzido. Antes de enviar o orçamento, itens reservados ou pendentes podem ser cancelados conforme as regras da OS. Durante a avaliação, a composição enviada fica congelada. Ao recusar um serviço adicional, a OS marca o serviço como `RECUSADO` e o caso de uso coordena o cancelamento dos seus itens com o Item de Estoque: reservas retornam ao saldo e pendências são removidas. Um serviço com situação `PENDENTE` ou `RECUSADO` não pode ser executado nem integrar o valor aprovado. A aprovação inicial marca como `APROVADO` todos os serviços ativos enviados; em ciclos posteriores, a decisão se aplica individualmente a cada serviço adicional. O total aprovado e o total pendente são calculados a partir das situações dos serviços ativos; serviços recusados não integram nenhum dos dois totais. Não se mantém no domínio um total acumulado separado do estado dos serviços; a auditoria da aplicação trata o histórico das decisões e dos valores. Pagamentos estão fora do escopo.

Uma OS precisa conter ao menos um `ServicoDaOS` para iniciar o diagnóstico e enviar orçamento. A decisão do cliente sobre o orçamento inicial é registrada explicitamente como aprovação ou rejeição. Ao aprovar, todos os Serviços da OS ativos enviados passam a `APROVADO`, mas o status da OS não muda por essa decisão e permanece `AGUARDANDO APROVAÇÃO` até o mecânico iniciar a execução. Enquanto nenhuma decisão do cliente foi registrada, o atendente pode finalizar a OS; esse encerramento cancela itens reservados ou pendentes, devolve reservas ao saldo livre e remove pendências. Assim que o cliente registra aprovação ou rejeição, essa ação do atendente não se aplica. A rejeição do orçamento inicial finaliza a OS por decisão do cliente. Durante a execução, somente o mecânico pode finalizar a OS, depois da conclusão de todos os serviços aprovados; um serviço impedido por Item do Serviço pendente aguarda o recebimento e a reserva desse item.

**Casos de uso e consultas:** criar, listar, consultar e detalhar OS. O cliente autenticado pode consultar o andamento, orçamento e serviços somente das OS vinculadas ao Cliente associado à sua Conta; os atendimentos anteriores devem ser recuperáveis como histórico de cliente e veículo. Listagens e consultas podem usar modelos de leitura e não precisam ser operações da raiz.

O número da OS é um identificador único em formato UUID, gerado no recebimento. O histórico considera os dados transacionais armazenados, os registros de auditoria e os logs da aplicação, com estratégia de auditoria ainda a definir. Quais fatos de negócio serão apresentados e os detalhes de consulta ainda serão definidos.

#### Reparos adicionais

Os serviços solicitados pelo cliente são registrados enquanto a OS está `RECEBIDA`. Depois que o mecânico inicia o diagnóstico, cada serviço descoberto nessa etapa é incluído como `ServicoDaOS` com `adicional = verdadeiro`, referência ao `Servico` do catálogo, descrição e preço aplicado próprios, e situação orçamentária `PENDENTE`. O adicional pode possuir seus próprios Itens do Serviço.

Ao enviar o orçamento, a OS passa a **Aguardando aprovação** e a composição enviada fica congelada. Na aprovação inicial, todos os serviços ativos incluídos são marcados como `APROVADO`. Se uma nova necessidade for identificada durante a execução, uma ação do mecânico retorna a OS a **Em diagnóstico**; após incluir os novos serviços adicionais, ele envia novamente o orçamento e a OS volta a **Aguardando aprovação**. O cliente decide cada adicional pendente. A aprovação muda somente esse serviço para `APROVADO` e seu valor passa a integrar o total aprovado atual. A recusa muda sua situação para `RECUSADO`, cancela o serviço e seus itens de estoque e não finaliza a OS. Resolvidas as decisões dos adicionais, a OS retorna a **Em execução**. A recusa do orçamento inicial permanece distinta: finaliza a OS e cancela seus itens ainda ativos.

O total aprovado é calculado somando os serviços ativos com situação `APROVADO`; o orçamento pendente é calculado somando os serviços ativos com situação `PENDENTE`. Serviços `RECUSADO` são excluídos. Esses valores são cálculos do estado atual da OS, sem guardar um total histórico inicial ou acumulado separado. A estratégia para auditar as alterações persistidas ainda será definida; os fatos de negócio e sua apresentação no histórico ainda serão detalhados. Pagamentos não fazem parte deste escopo.

### Acesso e notificações do cliente

O cliente autentica-se por uma Conta com o papel `CLIENTE`. A camada de aplicação obtém o identificador do Cliente a partir da Conta autenticada e verifica esse vínculo em cada consulta, decisão de orçamento e assinatura de notificações. A decisão de orçamento inicial usa `cliente:decidir-orcamento`; a consulta das próprias OS e o fluxo de notificações têm permissões próprias, sem conceder ao cliente o escopo administrativo de consulta de todas as OS.

O fluxo SSE `GET /api/notificacoes` reúne todas as OS do Cliente autenticado. Cada mudança de status da OS e cada inclusão, decisão orçamentária, início ou conclusão de um `ServicoDaOS` gera um evento, inclusive a decisão individual de um adicional quando o status da OS permanece igual. O evento é disponibilizado somente depois da confirmação da operação. A conexão recebe eventos novos enquanto está ativa, sem replay após reconexão; as consultas autenticadas da OS continuam disponíveis para obter o estado atual.

### Item de Estoque

`ItemEstoque` é o Aggregate Root de cada peça ou insumo físico controlado pela oficina. O catálogo é a visão/conjunto dos itens de estoque disponíveis para consulta e manutenção; ele não é um agregado único.

Cada Item de Estoque controla:

- identificação e descrição da peça ou insumo;
- tipo: peça ou insumo;
- saldo disponível;
- baixa e reposição;
- pendências de OS relacionadas ao item, referenciadas pelo identificador UUID do Item do Serviço;
- pedidos de compra gerados a partir dessas pendências e seus recebimentos.

`PedidoDeCompra` é uma entidade interna do agregado Item de Estoque, não uma raiz de agregado independente. Cada pedido possui UUID próprio e referencia o Item do Serviço de origem; a raiz Item de Estoque protege sua geração e seu recebimento integral.

O saldo disponível é a quantidade livre para novas reservas. Ao reservar um item para um serviço, a quantidade correspondente é descontada desse saldo; o consumo posterior não volta a descontá-la.

**Operações e regras da raiz:** atualizar os dados do item, registrar entrada ou reposição, reservar uma quantidade para um serviço, registrar ou remover pendências relacionadas e gerar ou receber pedidos de compra. Uma reserva não pode exceder o saldo disponível; se o saldo não cobrir toda a quantidade necessária, o estoque não é reduzido parcialmente e o Item do Serviço fica pendente. O cancelamento de um item reservado devolve sua quantidade ao saldo; o cancelamento de um item pendente remove a referência de pendência. Cada Pedido de Compra possui UUID próprio, atende integralmente a necessidade de um único Item do Serviço, referencia esse item por UUID e representa a compra efetiva. O caso de uso só pode solicitar o pedido quando o `ServicoDaOS` de origem estiver `APROVADO`; uma aprovação anterior de outro orçamento da OS não autoriza compra para um serviço adicional ainda pendente. O pedido não passa por aprovação própria, não é rejeitado ou expirado e não tem recebimento parcial. A geração dos pedidos não segue prioridade FIFO.

A exclusão de peça ou insumo exige saldo zero e ausência de pendências, pedidos e itens de serviço, inclusive cancelados ou utilizados. Os itens de serviço permanecem na OS para rastreio. Não há desativação desses itens. O [inventário de vínculos](../implementacao/vinculos-exclusao-estoque.md) detalha as referências atuais e suas proteções concorrentes.

Exemplo de inclusão e reserva coordenadas por um caso de uso:

```text
ordem = carregarOrdemDeServico(ordemId)
item = carregarItemEstoque(itemEstoqueId)
itemDoServico = ordem.incluirItem(servicoDaOsId, itemEstoqueId, quantidade)

se item.reservarSeHouverQuantidadeTotal(quantidade):
    ordem.registrarItemReservado(itemDoServico.id())
senao:
    item.registrarPendencia(itemDoServico.id(), quantidade)
    ordem.registrarItemPendente(itemDoServico.id())

confirmarNaMesmaTransacao(ordem, item)
```

O exemplo ilustra responsabilidades, não nomes ou assinaturas obrigatórios. O caso de uso coordena as raízes; nenhuma raiz altera diretamente o estado interno da outra. As operações de inclusão, reserva ou registro da pendência são confirmadas juntas na mesma transação.

## Catálogo de serviços

O catálogo reúne os serviços oferecidos pela oficina para cadastro, consulta, alteração e exclusão. Ao incluir um serviço na OS, registra-se um `ServicoDaOS` com os dados e o preço aplicados ao atendimento. Alterações ou exclusão posteriores no catálogo não modificam os serviços e orçamentos já registrados na OS.

Serviço é um conceito do domínio e não foi definido como agregado. Cada registro possui identidade própria em UUID; descrição e preço não têm regra de unicidade, então descrições repetidas podem coexistir. O `ServicoDaOS` é parte da Ordem de Serviço e suas alterações passam pela raiz da OS.

## Relações entre agregados

```text
Cliente
└── Veículo

Ordem de Serviço
├── clienteId
├── veiculoId
├── ServicoDaOS [0..N] (solicitado ou adicional)
│   └── ItemDoServico [0..N]
│       ├── itemEstoqueId
│       ├── quantidade
│       └── status
├── orçamento
└── status e histórico

Item de Estoque
├── tipo, saldo disponível, baixa e reposição
├── pendências [0..N] → itemDoServicoId
└── PedidoDeCompra [0..N] → itemDoServicoId, quantidade integral e recebimento
```

Uma Ordem de Serviço não incorpora objetos Cliente, Veículo ou Item de Estoque. Ela armazena seus identificadores e os dados necessários para preservar o histórico do atendimento.

## Ciclo do Item do Serviço

O `ItemDoServico` tem os seguintes estados:

```text
RESERVADO → UTILIZADO
    │
    └──→ CANCELADO

PENDENTE → RESERVADO
    │
    └──→ CANCELADO
```

- **Reservado:** quantidade descontada do saldo disponível do Item de Estoque e destinada ao serviço desde a inclusão do item na OS.
- **Pendente:** item incluído sem saldo suficiente. A pendência fica registrada no Item de Estoque e referencia o Item do Serviço por UUID; não reduz o saldo.
- **Utilizado:** item efetivamente aplicado no serviço; não há novo desconto, pois ele já ocorreu na reserva.
- **Cancelado:** item que não será utilizado e permanece na OS para registrar o ocorrido. O cancelamento de item reservado devolve sua quantidade ao saldo disponível; o cancelamento de item pendente remove sua pendência.

Não existe o estado `PREVISTO` para Item do Serviço. Na inclusão, o item fica `RESERVADO` quando há saldo para toda a quantidade ou `PENDENTE` quando não há; nunca se reserva parcialmente um Item do Serviço. Durante o diagnóstico, antes de enviar o orçamento da rodada atual, um item ligado a um serviço ainda não aprovado pode ser cancelado pelo usuário e permanece na OS para rastreio: a reserva retorna ao saldo livre ou a pendência é removida do Item de Estoque. Enquanto o orçamento enviado aguarda decisão, sua composição fica congelada. Após aprovação, os serviços e itens aprovados não podem ser alterados; uma nova necessidade é incluída em um novo diagnóstico como serviço adicional. A recusa de um adicional cancela somente o serviço e seus itens, liberando reservas e removendo pendências. O recebimento integral de um Pedido de Compra ainda pode mudar o estado operacional de um Item do Serviço de `PENDENTE` para `RESERVADO`. A rejeição do orçamento inicial finaliza a OS e cancela seus itens ainda ativos. Pedidos de Compra só podem existir para itens de serviços aprovados.

Depois da aprovação do `ServicoDaOS` de origem, o estoquista consulta as pendências de cada Item de Estoque e pode gerar, para cada Item do Serviço pendente, um Pedido de Compra integral. O recebimento integral atualiza o Item de Estoque e reserva a quantidade para o Item do Serviço de origem na mesma transação. Itens pendentes de um serviço adicional ainda não aprovado não podem gerar Pedido de Compra. Quando esse serviço for recusado, o caso de uso cancela seus itens na OS e coordena a liberação das reservas ou a remoção das pendências no Item de Estoque.

## Limites transacionais

- Alterações cadastrais de cliente e veículo ocorrem no agregado Cliente.
- Inclusão de serviços, elaboração de orçamento, aprovação/rejeição e mudanças de status ocorrem no agregado Ordem de Serviço.
- Entrada e reposição de peças e insumos ocorrem no agregado Item de Estoque.
- Um caso de uso pode coordenar agregados distintos, mas um agregado não altera diretamente o estado interno de outro.
- Antes de excluir um cadastro, o caso de uso verifica os vínculos pertencentes ao agregado. Cliente é bloqueado durante as operações de cadastro de veículo, abertura de OS e exclusão; chaves estrangeiras impedem a remoção de cliente ou veículo referenciado, inclusive em operações concorrentes.

Na inclusão ou cancelamento de um Item do Serviço, na recusa de um serviço adicional e no recebimento integral de um Pedido de Compra, o caso de uso coordena a Ordem de Serviço e o Item de Estoque na mesma transação. Cada raiz aplica e protege a mudança de seu próprio estado. Para gerar um Pedido de Compra, o caso de uso verifica que o `ServicoDaOS` de origem está aprovado antes de solicitar a geração ao agregado Item de Estoque. A rejeição do orçamento inicial finaliza a OS e cancela seus itens ativos; a recusa de um adicional cancela somente aquele serviço e seus itens. O caso de uso libera as quantidades reservadas ou remove as pendências correspondentes, sem gerar pedidos para serviços não aprovados.

Esta coordenação transacional entre agregados é uma decisão explícita para garantir consistência imediata nesses fluxos. O caso de uso executa as operações de cada raiz na mesma transação sem permitir que uma raiz altere o estado interno da outra. Os critérios de implementação e testes para concorrência e geração duplicada de pedidos estão no [mapeamento de refatoração](../implementacao/mapeamento-refatoracao-estoque.md).

## Relação com os demais artefatos

- O [quadro de Event Storming exportado](event-storming-final.png) apresenta os eventos, comandos, atores e políticas que fundamentam o modelo.
- A [Linguagem Ubíqua](linguagem-ubiqua.md) define os termos obrigatórios para código, APIs, testes e documentação.
- Os [requisitos funcionais](../requisitos-funcionais.md) e a [matriz de transições](../matriz-transicoes-os.md) detalham os fluxos; [Pontos em aberto](../pontos-abertos.md) reúne as decisões pendentes.
- A implementação deve refletir estes agregados, seus limites de consistência e as referências por identificador.
- O [mapeamento de refatoração do fluxo de estoque](../implementacao/mapeamento-refatoracao-estoque.md) identifica os pontos do código e das PRs abertas que precisam acompanhar este modelo.

Qualquer mudança em agregados, regras de transição ou limites transacionais deve atualizar este documento, a Linguagem Ubíqua e o Event Storming correspondente.
