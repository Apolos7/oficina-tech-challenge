# ADR-005 - Adoção do Hibernate Envers para auditoria

- **Data:** 12/12/2026
- **Status:** Rejeitada em 14/12/2026
- **Relacionadas:** [ADR-002 - Adoção de arquitetura hexagonal](ADR-002-adocao-arquitetura-hexagonal.md), [ADR-003 - Adoção do PostgreSQL](ADR-003-adocao-postgresql.md) e [ADR-004 - Migrações de banco de dados com Flyway](ADR-004-migracoes-banco-de-dados.md)

## Contexto

O histórico de atendimento de clientes, veículos e ordens de serviço deve ser consultável a partir dos dados transacionais e dos logs da aplicação, conforme os requisitos RF-41 e RF-45. Alterações de status, decisões de orçamento e movimentações de estoque são exemplos de fatos cujo detalhamento ainda precisa ser definido.

O projeto precisa de uma solução para auditar alterações em todas as tabelas e consultar o histórico, preservando a independência do domínio em relação à tecnologia de acesso a dados. O PostgreSQL é o banco principal e o Flyway controla a evolução versionada do esquema.

## Decisão

**Rejeição:** A proposta abaixo foi rejeitada porque o Hibernate Envers depende de entidades gerenciadas pelo Hibernate/JPA, enquanto o projeto utiliza JDBC Template para persistência. Uma solução compatível para auditoria e histórico será definida posteriormente. O texto original foi mantido para preservar o contexto histórico.

Adotar o **Hibernate Envers** como solução de auditoria do projeto. Todas as tabelas deverão ter suas alterações auditadas, sem seleção por critérios de adoção. Para as entidades de persistência mapeadas pelo Hibernate, o Envers manterá revisões que permitirão consultar seus estados históricos. A implementação deverá contemplar também as tabelas e operações que o Envers não consiga auditar diretamente, com mecanismos complementares quando necessários.

A implementação obterá o **ID do usuário autenticado** do contexto de autenticação e o registrará nos metadados de cada revisão do Envers, associando-o às alterações realizadas na transação. A auditoria deverá permitir identificar o registro manipulado, a operação realizada (inclusão, alteração ou exclusão) e as informações alteradas, por meio dos dados das revisões e da comparação dos estados quando aplicável. Os mecanismos complementares de auditoria também deverão associar o ID do usuário autenticado às alterações que registrarem.

A integração com Hibernate e Envers pertence aos adaptadores de persistência da infraestrutura. O domínio e suas regras não dependerão de Hibernate, Envers ou anotações de persistência. As tabelas de auditoria e suas alterações serão criadas e mantidas por migrations SQL versionadas, conforme a ADR-004.

O histórico produzido pelo Envers complementará os dados transacionais e os logs da aplicação; sua adoção não substitui automaticamente os logs nem define, por si só, o conteúdo ou a forma de consulta do histórico exigido pelos requisitos.

## Consequências

### Positivas

- Revisões das entidades auditadas poderão ser consultadas para recuperar estados anteriores e identificar o usuário autenticado responsável pelas alterações.
- A auditoria de persistência utiliza uma extensão do Hibernate, mantendo seus detalhes na infraestrutura.
- As estruturas de auditoria evoluem junto com o esquema controlado pelo Flyway.

### Custos e cuidados

- As tabelas de auditoria aumentam o volume de dados e exigem planejamento de armazenamento, retenção e acesso.
- O Envers não captura automaticamente todas as alterações possíveis: operações em massa que não disparam os eventos de ciclo de vida das entidades, como `CriteriaUpdate` e `CriteriaDelete`, não são auditadas. Fluxos que usem esses mecanismos precisam de tratamento compatível com os requisitos de auditoria.
- O Envers audita entidades mapeadas pelo Hibernate, não tabelas arbitrárias diretamente. A cobertura de tabelas técnicas, inclusive as próprias estruturas de auditoria e do Flyway, e de alterações fora do Hibernate precisa ser resolvida na implementação, sem criar recursão infinita de auditoria.
- A obtenção segura do ID autenticado e a apresentação dos fatos de negócio no histórico exigem implementação adicional. O histórico de revisões não equivale automaticamente a uma trilha completa de eventos de negócio nem registra automaticamente consultas de leitura.
- A implementação e os testes devem verificar as migrations, a associação do ID autenticado e a gravação e consulta das revisões, inclusive inclusão, alteração, exclusão, comportamento transacional e operações não cobertas pelo Envers.

## Alternativas consideradas

- **Auditoria própria na aplicação:** permitiria registrar fatos específicos de negócio, mas exigiria desenvolver e manter mecanismos de persistência e consulta do histórico.
- **Auditoria baseada apenas em logs:** poderia apoiar a investigação operacional, mas exigiria uma solução adicional para recuperar as revisões das entidades e atender às consultas históricas.

O Envers foi escolhido por oferecer versionamento e consulta de revisões integrados à persistência Hibernate. Essas alternativas ainda podem complementar a solução quando os fatos e as necessidades de consulta forem detalhados.

## Pendências

- Detalhar os fatos disponíveis para consulta, incluindo status da OS, decisões de orçamento e movimentações de estoque; a cobertura de todas as tabelas já está decidida.
- Definir e implementar como auditar tabelas técnicas e alterações não cobertas diretamente pelo Envers, evitando recursão infinita nas estruturas de auditoria.
- Implementar a obtenção do ID do contexto de autenticação e sua associação às revisões; definir como tratar operações sem usuário autenticado.
- Definir retenção, proteção, autorização de acesso e consulta ao histórico, em conformidade com os requisitos do projeto.
- Implementar a integração e as migrations, e testar a gravação, a consulta e as limitações das revisões.

## Referências

- [Hibernate ORM — Envers](https://hibernate.org/orm/envers/)
- [Hibernate ORM User Guide — Envers](https://docs.hibernate.org/orm/7.2/userguide/html_single/#envers)
