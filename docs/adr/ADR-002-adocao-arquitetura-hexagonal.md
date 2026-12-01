# ADR-002 - Adoção de arquitetura hexagonal no monólito

- **Data:** 30/11/2026
- **Status:** Aceita
- **Responsável:** Ítalo Martins de Deus
- **Origem:** [RFC-001 - Adoção de arquitetura hexagonal no monólito](../rfc/RFC-001-arquitetura-hexagonal.md)

## Contexto

O sistema de gestão de oficina possui regras de negócio relevantes para ordens de serviço, orçamentos, estoque, clientes e veículos. A aplicação será entregue inicialmente como um único back-end monolítico, mas precisa permitir testes confiáveis, manutenção e evolução sem acoplar as regras de negócio a HTTP, persistência, banco de dados ou frameworks.

Uma estrutura tradicional em camadas pode permitir que regras como transições de status, aprovação de orçamentos e controle de estoque sejam distribuídas entre controllers, services e repositories. Isso dificulta preservar os limites do domínio e testar seus comportamentos sem infraestrutura.

## Decisão

Adotamos arquitetura hexagonal no back-end monolítico.

O núcleo da aplicação será composto pelas camadas de domínio e aplicação. O domínio concentrará entidades, objetos de valor, agregados, serviços e eventos de domínio. A aplicação implementará os casos de uso e definirá portas de entrada e saída.

Os adaptadores de entrada, como a API REST e a autenticação, chamarão as portas de entrada. Os adaptadores de saída implementarão as portas usadas pela aplicação para persistência, transações, geração de tokens e futuras integrações externas. As dependências apontarão para o núcleo: o domínio não importará classes de HTTP, ORM, banco de dados ou framework.

Os controllers validarão o formato das requisições, invocarão os casos de uso e produzirão respostas HTTP. Regras de negócio e transições de estado permanecerão centralizadas no domínio. A solução continuará sendo um único deploy e não introduzirá microserviços nesta fase.

## Consequências

### Positivas

- O domínio pode ser testado sem banco de dados ou framework.
- Casos de uso podem utilizar implementações em memória das portas de saída em testes unitários.
- Regras de negócio ficam protegidas de detalhes de infraestrutura e mais fáceis de evoluir.
- Adaptadores REST e de persistência podem ser substituídos com menor impacto no núcleo.
- A organização reforça o alinhamento entre DDD e a implementação do monólito.

### Negativas e riscos

- A implementação terá mais interfaces, mapeamentos e classes do que uma solução em camadas mais simples.
- O time precisará manter disciplina para preservar a direção das dependências.
- O custo inicial pode ser maior para um MVP pequeno.
- A arquitetura não substitui decisões de modelagem, definição de agregados ou uma estratégia adequada de testes.

## Alternativas consideradas

### Monólito tradicional em camadas

Foi descartado porque, embora seja mais simples no início, oferece limites menos explícitos entre regras de negócio, controllers, services, repositories e infraestrutura. Para este domínio, esse risco de acoplamento supera a menor quantidade inicial de código.

### Microserviços

Foi descartada para esta fase porque aumenta a complexidade de comunicação, deploy, observabilidade e testes, sem atender à restrição de manter o MVP como um back-end monolítico. A arquitetura hexagonal permite evoluir o monólito sem antecipar essa divisão.
