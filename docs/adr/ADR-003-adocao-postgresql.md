# ADR-003 - Adoção do PostgreSQL

- **Data:** 01/12/2026
- **Status:** Aceita

## Contexto

O sistema precisa persistir informações de clientes, veículos, ordens de serviço, orçamentos e estoque. Esses dados possuem relacionamentos e participam de fluxos que exigem integridade e tratamento adequado de transações.

A aplicação será um monólito com arquitetura hexagonal, conforme a [ADR-002](ADR-002-adocao-arquitetura-hexagonal.md). A equipe discutiu as necessidades de persistência e já possui experiência no desenvolvimento com PostgreSQL.

## Decisão

Adotamos o **PostgreSQL 19** como banco de dados principal do monólito. O acesso aos dados ficará nos adaptadores de infraestrutura, por meio das portas usadas pela aplicação; o domínio não dependerá do banco ou de sua tecnologia de acesso.

O modelo relacional permite representar os relacionamentos entre os dados da oficina e aplicar restrições de integridade. O suporte a transações atende à necessidade de manter consistentes as operações dos fluxos de negócio. A experiência do time com PostgreSQL facilita seu uso e manutenção. A versão 19 segue a [política de suporte do PostgreSQL](https://www.postgresql.org/support/versioning/), que prevê cinco anos de suporte para cada versão principal.

## Consequências

### Positivas

- Os relacionamentos e as restrições podem ser expressos no banco de dados.
- As operações que envolvem alterações relacionadas podem utilizar transações.
- A persistência fica concentrada nos adaptadores, preservando o isolamento do domínio.

### Custos e cuidados

- O ambiente local e os ambientes de execução precisarão de uma instância configurada do PostgreSQL.
- O time precisará definir e manter a evolução do esquema, a configuração de acesso e os procedimentos de manutenção e recuperação.
- Os limites das transações e as regras de concorrência dos fluxos precisam ser aplicados e verificados na implementação.

## Alternativas consideradas

O MySQL foi considerado como alternativa. A equipe optou pelo PostgreSQL por sua experiência com a tecnologia e pela aderência ao padrão SQL, considerada relevante para a evolução das consultas e da modelagem do projeto. Ambos oferecem recursos relacionais e suporte a transações.

## Pendências

- Completar a configuração e o provisionamento dos ambientes além do ambiente local. A estratégia de migrações está registrada na [ADR-004](ADR-004-migracoes-banco-de-dados.md).
