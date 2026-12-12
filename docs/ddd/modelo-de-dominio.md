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

O e-mail aceita a forma não citada com caracteres ASCII, parte local de até 64 caracteres e domínio com pelo menos dois rótulos; pontos consecutivos ou nas extremidades de componentes não são aceitos. A validação de formato não verifica a existência da caixa postal. A inserção de um novo cliente aceita clientes sem veículos. Veículos são cadastrados posteriormente por meio da raiz Cliente, com placa única no banco e vínculo obrigatório ao cliente.

No cadastro de veículo, Cliente prepara uma inclusão individual a partir de uma cópia do agregado. A porta de persistência recebe essa inclusão, que contém o vínculo e os dados de um único veículo gerados pela raiz. Ela grava somente essa inclusão. Se a gravação falhar, a instância carregada permanece sem alterações; o resultado persistido pode ser consultado pela placa.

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

Cada `ServicoDaOS` pode possuir zero ou mais `ItemDoServico`. Um Item do Serviço referencia um `ItemEstoque`, informa a quantidade necessária e registra seu estado no atendimento. Ele existe somente dentro da OS e mantém o vínculo rastreável entre serviço, peça ou insumo e quantidade.

O vínculo com o estoque é feito pelo `itemEstoqueId` no Item do Serviço. A partir dessa relação, uma consulta pode identificar as OS e os itens de serviço associados a um item de estoque; o Item de Estoque não precisa armazenar referências à OS nem aos itens de serviço.

A OS preserva o preço aplicado no orçamento para fins comerciais e históricos. Isso não substitui o vínculo com o Item de Estoque, que continua sendo usado para reserva e consumo físico.

**Operações e regras da raiz:** incluir serviços e os itens necessários a cada serviço; gerar orçamento; registrar aprovação ou rejeição; propor reparos adicionais e registrar a decisão do cliente. A raiz controla seus componentes internos e as mudanças de status. Serviços autorizados podem ser executados conforme as regras da OS; um reparo adicional pendente ou recusado não pode ser executado nem cobrado.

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
- pendências por indisponibilidade.

O saldo disponível é a quantidade livre para novas reservas. Ao reservar um item para um serviço, a quantidade correspondente é descontada desse saldo; o consumo posterior não volta a descontá-la.

**Operações e regras da raiz:** atualizar os dados do item, registrar entrada ou reposição e reservar uma quantidade para um serviço. Uma reserva não pode exceder o saldo disponível; uma tentativa sem saldo suficiente não deve reduzir o estoque nem ser registrada como reserva. Cadastro, consultas e exclusão são coordenados por casos de uso.

A exclusão de peça ou insumo é recusada quando houver vínculos que precisem ser preservados, como reserva ou uso em uma OS. Não há desativação desses itens. Os demais vínculos impeditivos ainda precisam ser identificados.

Exemplo de fluxo coordenado por um caso de uso após a aprovação do orçamento:

```text
item = consultarItemEstoque(itemEstoqueId)
item.reservar(quantidade)           // valida e reduz o saldo disponível
ordem.registrarItemReservado(servicoDaOs, itemEstoqueId, quantidade)
persistirAlteracoesConformeEstrategiaDefinida()
```

Se não houver saldo suficiente, o item da OS permanece previsto e registra-se a pendência. O exemplo ilustra responsabilidades, não uma ordem técnica de persistência ou uma estratégia transacional já escolhida.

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
└── tipo, saldo disponível, baixa, reposição e pendência
```

Uma Ordem de Serviço não incorpora objetos Cliente, Veículo ou Item de Estoque. Ela armazena seus identificadores e os dados necessários para preservar o histórico do atendimento.

## Ciclo do Item do Serviço

O `ItemDoServico` tem os seguintes estados:

```text
PREVISTO → RESERVADO → UTILIZADO
    │
    └──→ CANCELADO
```

- **Previsto:** item incluído no serviço e considerado no orçamento, sem impactar o estoque.
- **Reservado:** quantidade descontada do saldo disponível do Item de Estoque e destinada ao serviço.
- **Utilizado:** item efetivamente aplicado no serviço; não há novo desconto, pois ele já ocorreu na reserva.
- **Cancelado:** item previsto que não será utilizado e permanece na OS para registrar o ocorrido após a rejeição do orçamento.

Não existe o estado `LIBERADO`. Se o orçamento for rejeitado, a OS é finalizada e seus itens previstos passam a `CANCELADO`, permanecendo registrados. Como a reserva ocorre somente após a aprovação, não há reserva a devolver nesse fluxo; a transição de `RESERVADO` para `CANCELADO` não faz parte dele. A exclusão para corrigir uma inclusão indevida só é permitida enquanto o item estiver `PREVISTO` e o orçamento ainda não tiver sido aprovado. Após a aprovação, o item não é excluído como correção de engano.

A reserva ocorre somente após a aprovação do orçamento. Permanece em aberto como tratar o item e a OS quando não há estoque suficiente para a reserva, incluindo os efeitos no andamento da OS e o atendimento da pendência após reposição. A presença de um item previsto não garante disponibilidade.

## Limites transacionais

- Alterações cadastrais de cliente e veículo ocorrem no agregado Cliente.
- Inclusão de serviços, elaboração de orçamento, aprovação/rejeição e mudanças de status ocorrem no agregado Ordem de Serviço.
- Entrada e reposição de peças e insumos ocorrem no agregado Item de Estoque.
- Um caso de uso pode coordenar agregados distintos, mas um agregado não altera diretamente o estado interno de outro.
- Antes de excluir um cadastro, o caso de uso verifica vínculos que impeçam a exclusão. A persistência deve preservar a integridade desses vínculos inclusive diante de operações concorrentes; a estratégia técnica ainda será definida.

Quando a reserva for realizada, o caso de uso coordena a OS e os itens de estoque: cada Item de Estoque valida a disponibilidade e reduz seu saldo, enquanto os respectivos Itens do Serviço passam para `RESERVADO`. Se não houver saldo suficiente, o item permanece `PREVISTO` e a pendência é registrada. A política de atendimento da pendência após a reposição ainda deve ser definida.

Conforme as aulas, a regra geral é alterar um agregado por transação. A estratégia para coordenar OS e estoque e garantir consistência em reservas concorrentes ainda deve ser definida; uma transação envolvendo múltiplos agregados é uma possibilidade técnica, não uma decisão assumida neste modelo.

## Relação com os demais artefatos

- O [quadro de Event Storming exportado](event-storming-final.png) apresenta os eventos, comandos, atores e políticas que fundamentam o modelo.
- A [Linguagem Ubíqua](linguagem-ubiqua.md) define os termos obrigatórios para código, APIs, testes e documentação.
- Os [requisitos funcionais](../requisitos-funcionais.md) e a [matriz de transições](../matriz-transicoes-os.md) detalham os fluxos; [Pontos em aberto](../pontos-abertos.md) reúne as decisões pendentes.
- A implementação deve refletir estes agregados, seus limites de consistência e as referências por identificador.

Qualquer mudança em agregados, regras de transição ou limites transacionais deve atualizar este documento, a Linguagem Ubíqua e o Event Storming correspondente.
