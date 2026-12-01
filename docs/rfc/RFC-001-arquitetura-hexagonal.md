# RFC-001 - Adoção de arquitetura hexagonal no monólito

- **Data:** 26/11/2026
- **Status:** Encerrada (Aprovada)
- **Responsável:** Ítalo Martins de Deus

## Resumo

Foi aprovada a adoção de uma arquitetura hexagonal para o back-end monolítico do sistema da oficina.

A decisão mantém as regras de negócio isoladas de frameworks, banco de dados e interfaces externas, facilitando testes, manutenção e evolução do sistema. A decisão formal está registrada na [ADR-002](../adr/ADR-002-adocao-arquitetura-hexagonal.md).

## Resultado da revisão

A proposta foi aprovada pelo time em 30/11/2026. A solução será implementada como um único back-end monolítico com arquitetura hexagonal; não haverá divisão em microserviços nesta fase.

Os itens antes listados como pontos em aberto passam a orientar o detalhamento e a implementação da decisão, sem alterar a direção arquitetural aprovada.

## Problema

O sistema precisa atender a diferentes fluxos de negócio, como:

- Criação e acompanhamento de ordens de serviço;
- Geração e aprovação de orçamentos;
- Cadastro de clientes, veículos, serviços e peças;
- Controle de estoque;
- Autenticação das APIs administrativas.

Como o projeto utiliza DDD e possui regras importantes de negócio, concentrar responsabilidades em controllers, services e repositories pode aumentar o acoplamento com frameworks e dificultar os testes.

Também existe o risco de que regras como transições de status, validação de dados e controle de estoque sejam espalhadas pela aplicação.

## Proposta técnica

Adotar uma arquitetura hexagonal dentro de um único monólito.

A solução será organizada em três níveis principais:

1. **Domínio:** regras de negócio, entidades, objetos de valor, agregados e eventos de domínio.
2. **Aplicação:** casos de uso, orquestração das operações e definição das portas.
3. **Adaptadores e infraestrutura:** API REST, autenticação, persistência, banco de dados e documentação Swagger.

As dependências devem apontar para o núcleo da aplicação. O domínio não deve depender de HTTP, ORM, banco de dados ou framework.

```mermaid
flowchart LR
    CLIENTE[Cliente ou usuário administrativo]
    REST[Adaptador REST]
    PORT_IN[Portas de entrada]
    UC[Casos de uso]
    DOMAIN[Domínio]
    PORT_OUT[Portas de saída]
    PERSIST[Adaptador de persistência]
    DB[(Banco de dados)]

    CLIENTE --> REST
    REST --> PORT_IN
    PORT_IN --> UC
    UC --> DOMAIN
    UC --> PORT_OUT
    PORT_OUT --> PERSIST
    PERSIST --> DB
```

### Organização inicial

```text
src/
├── domain/
│   ├── entities/
│   ├── value-objects/
│   ├── aggregates/
│   ├── domain-services/
│   └── domain-events/
├── application/
│   ├── use-cases/
│   └── ports/
│       ├── in/
│       └── out/
├── adapters/
│   ├── in/
│   │   ├── rest/
│   │   └── authentication/
│   └── out/
│       └── persistence/
└── config/
```

Os nomes dos diretórios são apenas uma sugestão e podem ser adaptados à linguagem e ao framework escolhidos.

### Domínio

O domínio deve concentrar as regras relacionadas a:

- Ordem de serviço;
- Status e transições da ordem de serviço;
- Serviços executados;
- Peças e insumos;
- Orçamento;
- Aprovação ou rejeição do orçamento;
- Clientes e veículos;
- Controle de estoque;
- Validação de CPF, CNPJ e placa de veículo.

O [mapa semântico do Event Storming](../ddd/event-storming-llm.json) identifica Cliente, Ordem de Serviço e Estoque como agregados. Os limites e relacionamentos entre eles permanecem sujeitos à validação do time: o export não preserva as conexões de origem e destino, e as relações foram reconstruídas a partir do quadro. A [linguagem ubíqua](../ddd/linguagem-ubiqua.md) registra os termos e contextos candidatos para orientar essa validação.

### Camada de aplicação

A camada de aplicação deve expor casos de uso, por exemplo:

- `CriarOrdemDeServico`;
- `AdicionarItensNaOrdemDeServico`;
- `GerarOrcamento`;
- `AprovarOrcamento`;
- `RejeitarOrcamento`;
- `IniciarDiagnostico`;
- `FinalizarOrdemDeServico`;
- `ConsultarOrdemDeServico`;
- `ControlarEstoque`;
- `CadastrarCliente`;
- `CadastrarVeiculo`.

Os casos de uso serão responsáveis por coordenar as operações, controlar as transações e utilizar as portas de saída necessárias.

### Portas de entrada

As portas de entrada representam as operações que a aplicação oferece para os adaptadores externos.

Exemplo:

```text
CriarOrdemDeServicoInputPort
AprovarOrcamentoInputPort
ConsultarOrdemDeServicoInputPort
```

Os controllers REST devem apenas validar o formato da requisição, chamar as portas de entrada e retornar a resposta HTTP adequada.

### Portas de saída

As portas de saída abstraem recursos externos usados pelos casos de uso.

Exemplos:

```text
OrdemDeServicoRepository
ClienteRepository
VeiculoRepository
EstoqueRepository
TransactionManager
TokenProvider
```

As implementações dessas interfaces ficarão nos adaptadores de infraestrutura.

### Adaptadores

Os adaptadores de entrada serão responsáveis por:

- Expor as APIs REST;
- Autenticar usuários administrativos com JWT;
- Validar os dados de entrada da requisição;
- Documentar os endpoints com Swagger ou OpenAPI.

Os adaptadores de saída serão responsáveis por:

- Persistir dados no banco escolhido;
- Implementar os repositories;
- Mapear entidades de domínio para modelos de persistência;
- Configurar transações;
- Integrar serviços externos, caso sejam necessários.

## Impacto esperado

### Benefícios

- Isolamento das regras de negócio;
- Maior facilidade para testar o domínio sem banco ou framework;
- Redução do acoplamento com a tecnologia de persistência;
- Possibilidade de trocar o adaptador REST ou o banco com menor impacto;
- Melhor organização dos casos de uso;
- Maior alinhamento entre DDD e implementação;
- Facilidade para evoluir o monólito sem antecipar uma divisão em microserviços.

### Custos e limitações

- Maior quantidade de interfaces, mapeamentos e classes;
- Necessidade de disciplina para preservar a direção das dependências;
- Possível aumento de código para um MVP pequeno;
- A arquitetura não elimina a necessidade de boas decisões de modelagem e testes.

### Restrições

- A aplicação continuará sendo um único back-end monolítico;
- Não será criada uma arquitetura de microserviços nesta fase;
- O sistema utilizará uma implantação única e, inicialmente, um banco principal.

## Alternativas consideradas

### Monólito tradicional em camadas

É uma alternativa simples e compatível com o escopo do desafio. Porém, pode permitir que regras de negócio fiquem espalhadas entre controllers, services e repositories, aumentando o acoplamento com frameworks e infraestrutura.

Foi considerada, mas a arquitetura hexagonal oferece limites mais explícitos entre o domínio e os recursos externos.

### Microserviços

Não são recomendados para o MVP, pois aumentariam a complexidade operacional, de comunicação, observabilidade, deploy e testes.

Além disso, o desafio exige um back-end monolítico.

## Critérios de validação

A proposta será considerada adequada se:

- O domínio puder ser testado sem subir o banco de dados;
- Os casos de uso puderem utilizar repositories em memória nos testes unitários;
- O domínio não importar classes de HTTP, ORM ou framework;
- Os fluxos principais forem testados por testes unitários e de integração;
- A criação e o acompanhamento da ordem de serviço funcionarem pela API REST;
- As transições de status forem controladas por regras centralizadas;
- A autenticação JWT estiver restrita às APIs administrativas;
- A cobertura mínima de 80% for atingida nos domínios críticos.

## Pendências de implementação

- Identificação final dos bounded contexts e validação dos limites e relacionamentos dos agregados, incluindo as relações reconstruídas no Event Storming;
- Matriz oficial de transições de status e relação de **em análise** com os seis status exigidos;
- Tratamento da rejeição de orçamento e dos serviços adicionais, incluindo sua aprovação e efeito sobre o orçamento;
- Estratégia de autorização dos diferentes perfis de usuário;
- Definição de canal e integração externa para as notificações ao cliente previstas no fluxo;
- Estratégia de auditoria das alterações da ordem de serviço;
- Definição dos limites transacionais envolvendo ordem de serviço e estoque.

## Próximos passos

1. Validar os limites do domínio e as relações reconstruídas a partir do Event Storming.
2. Definir os limites dos agregados, a matriz de transições de status e os limites transacionais.
3. Implementar a estrutura inicial do monólito conforme a [ADR-002](../adr/ADR-002-adocao-arquitetura-hexagonal.md).
4. Validar a arquitetura com testes dos principais casos de uso.
