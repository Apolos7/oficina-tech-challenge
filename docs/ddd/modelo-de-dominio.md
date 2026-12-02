# Modelo de Domínio — Sistema de Gestão de Oficina Mecânica

## Propósito

Este documento registra o modelo de domínio acordado pelo time a partir do Event Storming e da linguagem ubíqua. Ele é a referência para a implementação, os testes e a evolução da documentação DDD.

## Bounded Context

O sistema possui um único **Bounded Context**: **Gestão da Oficina**. Nele, atendimento ao cliente, execução de serviços e controle de peças e insumos compartilham a mesma linguagem ubíqua e o mesmo modelo de domínio.

## Agregados

### Cliente

`Cliente` é o Aggregate Root responsável pela identificação do cliente, por CPF ou CNPJ, e pelos veículos a ele vinculados.

- Um veículo pertence a um único cliente.
- Veículos são mantidos por meio do agregado Cliente.
- A Ordem de Serviço referencia cliente e veículo somente por seus identificadores.

### Ordem de Serviço

`OrdemDeServico` é o Aggregate Root central do atendimento de um veículo.

Ele controla:

- identificação do cliente e do veículo atendido;
- serviços solicitados ou executados, que existem somente dentro da OS;
- itens de estoque demandados por cada serviço;
- orçamento, aprovação ou rejeição;
- status e histórico do atendimento.

Cada `ServicoDaOS` pode possuir zero ou mais `ItemDoServico`. Um Item do Serviço referencia um `ItemEstoque`, informa a quantidade necessária e registra seu estado no atendimento. Ele existe somente dentro da OS e mantém o vínculo rastreável entre serviço, peça ou insumo e quantidade.

A OS preserva o preço aplicado no orçamento para fins comerciais e históricos. Isso não substitui o vínculo com o Item de Estoque, que continua sendo usado para reserva e consumo físico.

### Item de Estoque

`ItemEstoque` é o Aggregate Root de cada peça ou insumo físico controlado pela oficina. O catálogo é a visão/conjunto dos itens de estoque disponíveis para consulta e manutenção; ele não é um agregado único.

Cada Item de Estoque controla:

- identificação e descrição da peça ou insumo;
- tipo: peça ou insumo;
- saldo disponível;
- baixa e reposição;
- pendências por indisponibilidade.

O saldo disponível é a quantidade livre para novas reservas. Ao reservar um item para um serviço, a quantidade correspondente é descontada desse saldo; o consumo posterior não volta a descontá-la.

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
```

- **Previsto:** item incluído no serviço e considerado no orçamento, sem impactar o estoque.
- **Reservado:** orçamento aprovado e quantidade descontada do saldo disponível do Item de Estoque.
- **Utilizado:** item efetivamente aplicado no serviço; não há novo desconto, pois ele já ocorreu na reserva.

Não existe o estado `LIBERADO`. Quando um item reservado é removido da OS, ou quando o atendimento é cancelado, sua quantidade retorna ao saldo disponível e o Item do Serviço é removido.

## Limites transacionais

- Alterações cadastrais de cliente e veículo ocorrem no agregado Cliente.
- Inclusão de serviços, elaboração de orçamento, aprovação/rejeição e mudanças de status ocorrem no agregado Ordem de Serviço.
- Entrada e reposição de peças e insumos ocorrem no agregado Item de Estoque.
- Um caso de uso pode coordenar agregados distintos, mas um agregado não altera diretamente o estado interno de outro.

Na aprovação de orçamento, o caso de uso coordena a OS e os itens de estoque: cada Item de Estoque valida a disponibilidade e reduz seu saldo, enquanto os respectivos Itens do Serviço passam para `RESERVADO`. Se não houver saldo suficiente, o item permanece `PREVISTO` e a pendência é registrada conforme a regra de negócio.

## Relação com os demais artefatos

- O [Event Storming](event-storming-llm.json) registra os eventos, comandos, atores e políticas que fundamentam o modelo.
- A [Linguagem Ubíqua](linguagem-ubiqua.md) define os termos obrigatórios para código, APIs, testes e documentação.
- A implementação deve refletir estes agregados, seus limites de consistência e as referências por identificador.

Qualquer mudança em agregados, regras de transição ou limites transacionais deve atualizar este documento, a Linguagem Ubíqua e o Event Storming correspondente.
