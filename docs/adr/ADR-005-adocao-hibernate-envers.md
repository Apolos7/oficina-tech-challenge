# ADR-005 - Adoção do Hibernate Envers para auditoria

- **Data:** 12/12/2026
- **Status:** Rejeitada em 14/12/2026
- **Relacionadas:** [ADR-002 - Adoção de arquitetura hexagonal](ADR-002-adocao-arquitetura-hexagonal.md), [ADR-003 - Adoção do PostgreSQL](ADR-003-adocao-postgresql.md) e [ADR-004 - Migrações de banco de dados com Flyway](ADR-004-migracoes-banco-de-dados.md)

## Contexto

O projeto precisa de auditoria das alterações e de consulta ao histórico de clientes, veículos e ordens de serviço, conforme os requisitos RF-41 e RF-45. A persistência utiliza JDBC Template, o PostgreSQL é o banco principal e o Flyway controla a evolução do esquema.

## Decisão

Rejeitar a adoção do Hibernate Envers. A solução depende do mapeamento e do ciclo de vida de entidades gerenciadas pelo Hibernate/JPA, enquanto o projeto utiliza JDBC Template para acesso aos dados. Sua adoção exigiria introduzir outra abordagem de persistência para atender à auditoria.

A estratégia de auditoria compatível com JDBC Template ainda será definida. A rejeição não elimina a necessidade de auditar alterações, identificar o usuário responsável e disponibilizar o histórico exigido pelos requisitos. Os detalhes de cobertura, implementação e consulta estão registrados em [pontos em aberto](../pontos-abertos.md#auditoria-e-histórico).

## Consequências

- Não será introduzida uma dependência de Hibernate/JPA para essa finalidade.
- É necessário escolher e implementar uma solução de auditoria compatível com a persistência existente, incluindo sua integração transacional e a evolução do esquema via migrations quando aplicável.
- Os dados transacionais e logs da aplicação podem contribuir para o histórico, mas os fatos apresentados e a forma de consulta ainda precisam ser definidos.
