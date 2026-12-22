# Arquitetura C4 da Gestão da Oficina

Os diagramas apresentam a arquitetura da solução em três níveis. A Gestão da Oficina é um único contexto delimitado e seu back-end é um monólito com arquitetura hexagonal.

## Contexto

Atendente, mecânico, estoquista e cliente interagem com o sistema durante o atendimento da ordem de serviço. O cliente autentica-se, consulta as próprias OS, registra decisões sobre orçamentos e reparos adicionais e acompanha mudanças por SSE.

![Contexto da Gestão da Oficina](contexto.svg)

[Editar fonte Mermaid](contexto.mmd)

## Contêineres

Os usuários acessam o back-end Java e Spring Boot por APIs HTTP autenticadas; o cliente também recebe eventos por SSE. O monólito utiliza o PostgreSQL como banco de dados principal por meio de JDBC. O Flyway gerencia a evolução do esquema durante a inicialização.

![Contêineres da Gestão da Oficina](conteineres.svg)

[Editar fonte Mermaid](conteineres.mmd)

## Componentes

O adaptador REST invoca as portas de entrada implementadas pelos casos de uso. A aplicação coordena as operações e delega regras aos agregados. Ela usa portas de saída para acessar recursos externos. O adaptador de persistência implementa esses contratos e acessa o banco.

As setas **Invoca**, **Aciona** e **Lê e grava** indicam interações. **Implementa** representa a dependência de uma implementação em relação a seu contrato. Em execução, a chamada da aplicação pela porta de saída é atendida pelo adaptador de persistência.

![Componentes do back-end](componentes.svg)

[Editar fonte Mermaid](componentes.mmd)

O agregado Cliente controla seus veículos. A Ordem de Serviço referencia cliente, veículo e itens de estoque por identificadores. Item de Estoque controla seu saldo, reservas, pendências e Pedidos de Compra, que só podem ser gerados quando o Serviço da OS de origem estiver aprovado. A aplicação coordena as alterações de OS e estoque na mesma transação; cada agregado protege seu próprio estado. Os critérios de implementação para concorrência e prevenção de pedidos duplicados estão no [mapeamento de refatoração do fluxo de estoque](../../implementacao/mapeamento-refatoracao-estoque.md).

## Fontes e atualização

- [ADR-001 — Linguagem e framework](../../adr/ADR-001-definicao-linguagem-framework.md)
- [ADR-002 — Arquitetura hexagonal](../../adr/ADR-002-adocao-arquitetura-hexagonal.md)
- [ADR-003 — PostgreSQL](../../adr/ADR-003-adocao-postgresql.md)
- [ADR-004 — Migrações](../../adr/ADR-004-migracoes-banco-de-dados.md)
- [ADR-006 — Autorização baseada em papéis e escopos](../../adr/ADR-006-autorizacao-baseada-em-papeis-e-escopos.md)
- [ADR-007 — Notificações do cliente por SSE](../../adr/ADR-007-notificacoes-cliente-sse.md)
- [RFC-001 — Arquitetura hexagonal](../../rfc/RFC-001-arquitetura-hexagonal.md)
- [Modelo de domínio](../../ddd/modelo-de-dominio.md) e [linguagem ubíqua](../../ddd/linguagem-ubiqua.md)
- [Requisitos funcionais](../../requisitos-funcionais.md) e [pontos em aberto](../../pontos-abertos.md)

Após editar os arquivos Mermaid, execute o script a partir da raiz do repositório e revise os SVGs gerados.

```bash
./scripts/atualizar-diagramas-c4.sh
```

O script usa Node.js, `npx`, Mermaid CLI e Chrome ou Chromium. Para indicar o navegador, configure `PUPPETEER_EXECUTABLE_PATH`. As dependências ausentes do cache são baixadas pelo `npx`. [Sintaxe C4 do Mermaid](https://mermaid.js.org/syntax/c4.html)
