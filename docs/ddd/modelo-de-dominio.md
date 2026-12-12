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

**Operações e regras da raiz:** atualizar os dados do cliente e incluir ou atualizar veículos por meio de Cliente. A identificação do cliente usa CPF ou CNPJ válido; o veículo é identificado pela placa e pertence a um único cliente. A raiz controla as alterações dos veículos vinculados. Cadastro e consultas são coordenados por casos de uso; a verificação de duplicidade exige consulta aos dados existentes, pois não é uma regra que uma instância isolada possa garantir.

O cadastro exige e-mail e aceita telefone opcional. Quando informado, o telefone deve conter exatamente 11 dígitos, sem pontuação. Um Cliente criado pelo domínio segue essas mesmas regras. A busca normaliza CPF ou CNPJ nos formatos aceitos antes da consulta, sem validar os dígitos; a validação é feita ao criar um novo cliente.

O e-mail aceita a forma não citada com caracteres ASCII, parte local de até 64 caracteres e domínio com pelo menos dois rótulos; pontos consecutivos ou nas extremidades de componentes não são aceitos. A validação de formato não verifica a existência da caixa postal. A porta de inserção atual aceita somente clientes sem veículos e recusa os demais sem gravá-los; a persistência de veículos vinculados será implementada posteriormente.

Cliente ou veículo pode ser excluído para corrigir, por exemplo, um cadastro indevido, desde que não participe de uma OS nem possua outros vínculos que precisem ser preservados. Caso contrário, a exclusão é recusada e o cadastro permanece válido para atendimentos futuros. Não há desativação desses cadastros. Os demais vínculos impeditivos ainda precisam ser identificados.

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
- reparos adicionais propostos, suas decisões e seus estados de execução;
- orçamento, aprovação ou rejeição;
- status e histórico do atendimento.

Cada `ServicoDaOS` pode possuir zero ou mais `ItemDoServico`. Um Item do Serviço possui identificador UUID próprio, referencia um `ItemEstoque`, informa a quantidade necessária e registra seu estado no atendimento. Ele existe somente dentro da OS e mantém o vínculo rastreável entre serviço, peça ou insumo e quantidade.

O Item do Serviço mantém `itemEstoqueId`. Para que o Item de Estoque apresente suas pendências e associe um Pedido de Compra à demanda que o originou, sua pendência e o pedido referenciam o UUID do Item do Serviço. A referência é por identificador; nenhum agregado contém ou altera diretamente a entidade interna de outro agregado. A raiz da OS não mantém referência ao Pedido de Compra.

A OS preserva o preço aplicado no orçamento para fins comerciais e históricos. Isso não substitui o vínculo com o Item de Estoque, que continua sendo usado para reserva e consumo físico.

**Operações e regras da raiz:** incluir serviços e os itens necessários a cada serviço; corrigir a inclusão de itens; gerar orçamento; registrar aprovação ou rejeição; propor reparos adicionais e registrar a decisão do cliente. A raiz controla seus componentes internos e as mudanças de status. Ao incluir um item, o caso de uso coordena a raiz da OS e a raiz do Item de Estoque: o item é incluído como `RESERVADO` se houver saldo para toda a quantidade necessária ou como `PENDENTE` se não houver. Não há reserva parcial: quando o saldo não cobre a quantidade total, o item inteiro fica pendente e o saldo disponível não é reduzido. Itens podem ser cancelados enquanto a OS ainda não entrou em **Aguardando aprovação**. Ao entrar nesse status, a composição do orçamento fica congelada: o usuário não pode incluir, alterar nem cancelar individualmente os itens durante a avaliação ou após aprovação. A rejeição do orçamento é uma exceção: ao finalizar a OS, o sistema cancela os itens ainda reservados ou pendentes. O recebimento de um Pedido de Compra aprovado ainda pode mudar o estado operacional de `PENDENTE` para `RESERVADO`. A OS pode iniciar a execução com itens pendentes, mas um serviço que dependa de um item pendente não pode ser executado. Um reparo adicional pendente ou recusado não pode ser executado nem cobrado.

**Casos de uso e consultas:** criar, listar, consultar e detalhar OS. O cliente pode consultar o andamento e acessar o orçamento; os atendimentos anteriores devem ser recuperáveis como histórico de cliente e veículo. Listagens e consultas podem usar modelos de leitura e não precisam ser operações da raiz.

O número da OS é um identificador único em formato UUID, gerado no recebimento. O histórico é consultado a partir dos dados transacionais armazenados e dos logs da aplicação; os fatos disponíveis e os detalhes da consulta serão definidos na modelagem.

Exemplo de fluxo:

```text
ordem.adicionarServico(dadosDoCatalogo, precoAplicado)
ordem.adicionarItemAoServico(servicoDaOs, itemEstoqueId, quantidade)
ordem.gerarOrcamento()
ordem.registrarAprovacaoDoOrcamento()

reparo = ordem.proporReparoAdicional(servicoId, descricao, valorProposto)
ordem.executarReparo(reparo)  // rejeitado: decisão pendente
ordem.autorizarReparo(reparo)
ordem.executarReparo(reparo)  // permitido quanto à autorização
```

Uma recusa também impede execução e cobrança. O reparo referencia um `Servico` do catálogo e mantém sua própria descrição, decisão e valor proposto; não é um `ServicoDaOS`. Seu valor não compõe nem altera o orçamento original da OS. O exemplo não define o efeito da decisão sobre o status da OS ou o tratamento das peças necessárias, nem dispensa outras condições para executar o reparo.

#### Reparos adicionais

Quando uma nova necessidade é identificada, a OS registra um reparo adicional referenciando o `Servico` correspondente do catálogo, com descrição, valor proposto e decisão pendente. O valor proposto pertence ao reparo e permanece separado do orçamento originalmente gerado para a OS; autorizar o reparo não altera esse orçamento. A decisão do cliente é registrada como autorização ou recusa. Somente um reparo autorizado pode ser executado e cobrado.

As transições de status da OS relacionadas à autorização ou recusa e o tratamento das peças necessárias ainda precisam ser detalhados.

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

**Operações e regras da raiz:** atualizar os dados do item, registrar entrada ou reposição, reservar uma quantidade para um serviço, registrar ou remover pendências relacionadas e gerar ou receber pedidos de compra. Uma reserva não pode exceder o saldo disponível; se o saldo não cobrir toda a quantidade necessária, o estoque não é reduzido parcialmente e o Item do Serviço fica pendente. O cancelamento de um item reservado devolve sua quantidade ao saldo; o cancelamento de um item pendente remove a referência de pendência. Cada Pedido de Compra possui UUID próprio, atende integralmente a necessidade de um único Item do Serviço, referencia esse item por UUID e representa a compra efetiva. Só pode ser gerado após a aprovação do orçamento da OS de origem; não passa por aprovação própria, não é rejeitado ou expirado e não tem recebimento parcial. A geração dos pedidos não segue prioridade FIFO. Como a geração ocorre depois da aprovação, não existe Pedido de Compra a cancelar quando um item pendente é cancelado antes de Aguardando aprovação.

A exclusão de peça ou insumo é recusada quando houver vínculos que precisem ser preservados, como reserva ou uso em uma OS. Não há desativação desses itens. Os demais vínculos impeditivos ainda precisam ser identificados.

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

Serviço é um conceito do domínio e não foi definido como agregado. O `ServicoDaOS` é parte da Ordem de Serviço e suas alterações passam pela raiz da OS.

## Relações entre agregados

```text
Cliente
└── Veículo

Ordem de Serviço
├── clienteId
├── veiculoId
├── ServicoDaOS
│   └── ItemDoServico [0..N]
│       ├── itemEstoqueId
│       ├── quantidade
│       └── status
├── ReparoAdicional [0..N]
│   ├── servicoId (catálogo)
│   ├── descrição
│   ├── valor proposto
│   └── decisão e estado de execução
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

Não existe o estado `PREVISTO` para Item do Serviço. Na inclusão, o item fica `RESERVADO` quando há saldo para toda a quantidade ou `PENDENTE` quando não há; nunca se reserva parcialmente um Item do Serviço. Antes de a OS entrar em **Aguardando aprovação**, um item reservado ou pendente pode ser cancelado pelo usuário e permanece na OS para rastreio: a reserva retorna ao saldo livre ou a pendência é removida do Item de Estoque. Ao entrar em **Aguardando aprovação**, a composição do orçamento fica congelada e o usuário não pode mais incluir, alterar nem cancelar individualmente seus itens. O recebimento de um Pedido de Compra após aprovação ainda pode mudar o estado operacional de `PENDENTE` para `RESERVADO`. Se o orçamento for rejeitado, a OS é finalizada e os itens ainda reservados ou pendentes passam a `CANCELADO`; reservas retornam ao saldo livre e pendências são removidas. Nenhum Pedido de Compra pode existir nesse momento, pois sua geração só é permitida depois da aprovação do orçamento.

Depois que o orçamento da OS for aprovado, o estoquista consulta as pendências de cada Item de Estoque e pode gerar, para cada Item do Serviço pendente, um Pedido de Compra integral. O recebimento integral atualiza o Item de Estoque e reserva a quantidade para o Item do Serviço de origem na mesma transação. Como a composição da OS não pode ser cancelada após entrar em Aguardando aprovação, o Item do Serviço de origem permanece pendente até esse recebimento.

## Limites transacionais

- Alterações cadastrais de cliente e veículo ocorrem no agregado Cliente.
- Inclusão de serviços, elaboração de orçamento, aprovação/rejeição e mudanças de status ocorrem no agregado Ordem de Serviço.
- Entrada e reposição de peças e insumos ocorrem no agregado Item de Estoque.
- Um caso de uso pode coordenar agregados distintos, mas um agregado não altera diretamente o estado interno de outro.
- Antes de excluir um cadastro, o caso de uso verifica vínculos que impeçam a exclusão. A persistência deve preservar a integridade desses vínculos inclusive diante de operações concorrentes; a estratégia técnica ainda será definida.

Na inclusão ou cancelamento de um Item do Serviço e no recebimento integral de um Pedido de Compra, o caso de uso coordena a Ordem de Serviço e o Item de Estoque na mesma transação. Cada raiz aplica e protege a mudança do seu próprio estado. Para gerar um Pedido de Compra, o caso de uso verifica que o orçamento da OS de origem foi aprovado antes de solicitar a geração ao agregado Item de Estoque. A rejeição do orçamento ocorre antes dessa geração: o caso de uso cancela os itens na OS e libera as quantidades reservadas no estoque, sem deixar pedidos de compra associados a essa OS.

Esta coordenação transacional entre agregados é uma decisão explícita para garantir consistência imediata nesses fluxos. O caso de uso executa as operações de cada raiz na mesma transação sem permitir que uma raiz altere o estado interno da outra. Os critérios de implementação e testes para concorrência e geração duplicada de pedidos estão no [mapeamento de refatoração](../implementacao/mapeamento-refatoracao-estoque.md).

## Relação com os demais artefatos

- O [quadro de Event Storming exportado](event-storming-final.png) apresenta os eventos, comandos, atores e políticas que fundamentam o modelo.
- A [Linguagem Ubíqua](linguagem-ubiqua.md) define os termos obrigatórios para código, APIs, testes e documentação.
- Os [requisitos funcionais](../requisitos-funcionais.md) e a [matriz de transições](../matriz-transicoes-os.md) detalham os fluxos; [Pontos em aberto](../pontos-abertos.md) reúne as decisões pendentes.
- A implementação deve refletir estes agregados, seus limites de consistência e as referências por identificador.
- O [mapeamento de refatoração do fluxo de estoque](../implementacao/mapeamento-refatoracao-estoque.md) identifica os pontos do código e das PRs abertas que precisam acompanhar este modelo.

Qualquer mudança em agregados, regras de transição ou limites transacionais deve atualizar este documento, a Linguagem Ubíqua e o Event Storming correspondente.
