# Pontos em aberto

Este documento centraliza decisões e validações ainda pendentes. Os links indicam onde cada assunto aparece ou produz impacto; ao resolver um ponto, atualizar os documentos relacionados e o quadro de Event Storming quando aplicável. Tarefas de implementação já decididas não são, por si só, novas decisões.

## Domínio e fluxos

### Identificação e vínculos

- Identificar outros vínculos que devem impedir a exclusão de cliente, veículo, peça ou insumo, além daqueles já descritos no modelo.
- Definir a estratégia de persistência que preserve a integridade dos vínculos impeditivos de exclusão, inclusive diante de operações concorrentes.
- Documentos: [requisitos funcionais — RF-01 a RF-10](requisitos-funcionais.md), [linguagem ubíqua](ddd/linguagem-ubiqua.md), [modelo de domínio](ddd/modelo-de-dominio.md).

## Integração e infraestrutura

### Notificações e autorização do cliente

- Definir os canais e integrações das notificações ao cliente e como identificar/autorizá-lo para consultar sua OS e decidir o orçamento. A autorização das APIs profissionais está definida pela [ADR-005](adr/ADR-005-autorizacao-baseada-em-papeis-e-scopes.md); o uso de JWT nas APIs administrativas já está previsto.
- Documentos: [ADR-005](adr/ADR-005-autorizacao-baseada-em-papeis-e-scopes.md), [RFC-001](rfc/RFC-001-arquitetura-hexagonal.md), [linguagem ubíqua](ddd/linguagem-ubiqua.md), [requisitos funcionais](requisitos-funcionais.md).

### Acompanhamento da OS

- Definir como atender ao acompanhamento em tempo real exigido pelo enunciado, incluindo mecanismo e frequência de atualização. A consulta de andamento por API já está prevista nos requisitos.
- Documentos: [enunciado da fase 1](fase-1-tech-challenge.md), [requisitos funcionais — RF-40](requisitos-funcionais.md).

### Auditoria e histórico

- Definir e implementar uma estratégia de auditoria compatível com JDBC Template para as alterações em todas as tabelas, associando o ID do usuário autenticado aos registros.
- Definir como tratar operações sem usuário autenticado, tabelas técnicas e operações em massa, sem auditar recursivamente as estruturas de auditoria.
- Definir retenção, proteção, autorização de acesso e forma de consulta ao histórico; detalhar os fatos de negócio que serão apresentados.
- Documentos: [requisitos funcionais — RF-41 e RF-45](requisitos-funcionais.md), [modelo de domínio](ddd/modelo-de-dominio.md), [linguagem ubíqua](ddd/linguagem-ubiqua.md).

### Banco e ambientes

- Implementar o controle administrativo e de tráfego previsto na [ADR-004](adr/ADR-004-migracoes-banco-de-dados.md), incluindo caminhos HTTP, formatos de resposta e autorização independente do esquema pendente. Até então, o processo de entrega deve impedir a liberação prematura de tráfego.
- Definir a configuração e o provisionamento dos ambientes PostgreSQL além do ambiente local documentado.
- Definir como declarar e verificar a compatibilidade entre versões da aplicação e do esquema, além da estratégia de backup e restauração para recuperação.
- Documentos: [ADR-003](adr/ADR-003-adocao-postgresql.md), [ADR-004](adr/ADR-004-migracoes-banco-de-dados.md), [README](../README.md).
