# Pontos em aberto

Este documento centraliza decisões e validações ainda pendentes. Os links indicam onde cada assunto aparece ou produz impacto; ao resolver um ponto, atualizar os documentos relacionados e o quadro de Event Storming quando aplicável. Tarefas de implementação já decididas não são, por si só, novas decisões.

## Domínio e fluxos

### Estoque insuficiente e pendências

- Definir como a OS e o item avançam após aprovação do orçamento quando o saldo não permite a reserva, incluindo atendimento e prioridade das pendências após reposição. A reserva ocorre somente após aprovação; a pendência é persistente e sua representação não deve pressupor cópias independentes na OS e no estoque.
- Definir a estratégia de coordenação e consistência entre OS e estoque, inclusive concorrência entre reservas e representação da pendência, respeitando a referência `itemEstoqueId` no item do serviço.
- Documentos: [modelo de domínio](ddd/modelo-de-dominio.md), [linguagem ubíqua](ddd/linguagem-ubiqua.md), [requisitos funcionais — RF-12 a RF-16](requisitos-funcionais.md), [matriz de transições](matriz-transicoes-os.md), [ADR-003](adr/ADR-003-adocao-postgresql.md).

### Reparos adicionais e status da OS

- Definir como a autorização ou recusa de reparos adicionais afeta orçamento, peças e status; relacionar **em análise** aos seis status e às transições de retorno. Reparos não autorizados não podem ser executados nem cobrados.
- Validar a matriz completa e suas condições de estoque; confirmar se a priorização é obrigatória antes de iniciar toda OS aprovada. A rejeição do orçamento já finaliza a OS e cancela os itens previstos.
- Documentos: [modelo de domínio](ddd/modelo-de-dominio.md), [linguagem ubíqua](ddd/linguagem-ubiqua.md), [requisitos funcionais — RF-30 a RF-34](requisitos-funcionais.md), [matriz de transições](matriz-transicoes-os.md), [RFC-001](rfc/RFC-001-arquitetura-hexagonal.md).

### Identificação e vínculos

- Identificar outros vínculos que devem impedir a exclusão de cliente, veículo, peça ou insumo, além daqueles já descritos no modelo.
- Documentos: [requisitos funcionais — RF-01 a RF-08 e RF-20](requisitos-funcionais.md), [linguagem ubíqua](ddd/linguagem-ubiqua.md), [modelo de domínio](ddd/modelo-de-dominio.md).

### Histórico e auditoria

- Detalhar quais fatos estarão disponíveis e como será feita a consulta do histórico, a partir dos dados transacionais armazenados e dos logs da aplicação. Alterações de status, decisões de orçamento e movimentações de estoque são possíveis conteúdos a detalhar.
- Documentos: [modelo de domínio](ddd/modelo-de-dominio.md), [linguagem ubíqua](ddd/linguagem-ubiqua.md), [requisitos funcionais — RF-41 e RF-45](requisitos-funcionais.md), [RFC-001](rfc/RFC-001-arquitetura-hexagonal.md).

## Integração e infraestrutura

### Autorização e notificações

- Definir a autorização dos diferentes perfis e os canais e integrações das notificações ao cliente; o uso de JWT nas APIs administrativas já está previsto.
- Documentos: [RFC-001](rfc/RFC-001-arquitetura-hexagonal.md), [linguagem ubíqua](ddd/linguagem-ubiqua.md), [requisitos funcionais](requisitos-funcionais.md).

### Banco e ambientes

- Definir a estratégia de migrações e configuração dos ambientes PostgreSQL; documentar a execução quando a integração estiver implementada.
- Documentos: [ADR-003](adr/ADR-003-adocao-postgresql.md), [README](../README.md).
