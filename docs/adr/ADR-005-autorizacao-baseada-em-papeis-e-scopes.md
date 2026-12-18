# ADR-005 - Autorização baseada em papéis e scopes

- **Data:** 17/12/2026
- **Status:** Aceita
- **Relacionada:** [ADR-002 - Adoção de arquitetura hexagonal](ADR-002-adocao-arquitetura-hexagonal.md), [ADR-004 - Migrações de banco de dados](ADR-004-migracoes-banco-de-dados.md)

## Contexto

As APIs da oficina precisam autenticar contas de acesso e restringir operações conforme suas responsabilidades. Os atores do domínio são atendente, mecânico, estoquista e cliente. O atendente cuida do recebimento e entrega; o mecânico conduz diagnóstico e execução; o estoquista mantém saldo e atende pendências e pedidos de compra.

A aplicação segue arquitetura hexagonal: as regras operacionais ficam no domínio e nos casos de uso; HTTP e persistência são adaptadores. Autorização não deve introduzir dependências de segurança, HTTP ou banco no domínio nem nos casos de uso.

O cliente toma decisões sobre o orçamento e consulta a própria OS. Essas operações não representam acesso administrativo e ainda precisam de uma estratégia própria de identificação e autorização do cliente.

## Decisão

Adotar **controle de acesso baseado em papéis e scopes** (RBAC). Cada conta terá um ou mais papéis; cada papel concede um conjunto de scopes. Não haverá concessão de scopes diretamente à conta, pois isso dificulta revisar e manter as permissões efetivas de cada pessoa.

Os papéis iniciais serão `ADMINISTRADOR`, `ATENDENTE`, `MECANICO` e `ESTOQUISTA`. As permissões serão expressas em scopes nomeados por recurso e ação, como `cliente:read`, `ordem:diagnose` e `estoque:entry`. A matriz papel-scope deve conceder somente as ações necessárias às responsabilidades definidas no domínio. `ADMINISTRADOR` administra contas e papéis; não recebe automaticamente permissões operacionais apenas por ser administrador.

O login emitirá um JWT assinado, com o nome de usuário normalizado como subject, papéis, scopes efetivos e validade curta. A API validará assinatura, emissor e expiração e usará os scopes como authorities. As credenciais serão armazenadas com hash BCrypt. Senhas e chaves de assinatura serão fornecidas por configuração segura do ambiente, nunca por migrations ou valores padrão no código.

A autenticação e autorização HTTP ficarão no adaptador de entrada, com Spring Security. Cada método de controller declarará seu scope com `@Secured`; a configuração HTTP manterá apenas as rotas públicas explicitamente listadas, exigirá autenticação para a API e negará os demais caminhos. Os métodos de decisão de orçamento pelo cliente usam um scope ainda não concedido a nenhum papel, permanecendo inacessíveis até existir uma forma própria de identificar e autorizar o cliente. O adaptador de segurança poderá depender das portas da aplicação; o domínio e os casos de uso não dependerão dele.

As contas, papéis e scopes serão persistidos pelo adaptador JDBC, separados dos agregados operacionais. As migrations criam a estrutura e os papéis/scopes conhecidos, sem incluir credenciais. A primeira conta administrativa será provisionada por um fluxo controlado de inicialização/configuração, protegido para executar somente quando ainda não houver administrador.

As rotas administrativas de clientes, veículos, catálogo, OS, estoque e pedidos de compra exigirão scopes conforme a operação. Rotas de consulta do próprio cliente ou de decisão sobre seu orçamento serão negadas até que exista uma decisão específica para identificar e autorizar o cliente.

## Matriz inicial de responsabilidades

| Papel | Scopes funcionais iniciais |
| --- | --- |
| `ADMINISTRADOR` | `conta:create`, `conta:read` |
| `ATENDENTE` | `cliente:create`, `cliente:read`, `cliente:update`, `veiculo:create`, `veiculo:read`, `veiculo:update`, `ordem:receive`, `ordem:read`, `ordem:deliver`, `ordem:close`, `servico:create`, `servico:read`, `servico:update`, `servico:delete` |
| `MECANICO` | `ordem:read`, `ordem:diagnose`, `ordem:execute`, `ordem:finish` |
| `ESTOQUISTA` | `estoque:create`, `estoque:read`, `estoque:update`, `estoque:delete`, `estoque:entry`, `purchase:read`, `purchase:create`, `purchase:receive` |

As operações de manutenção do catálogo de serviços têm scopes próprios de leitura, criação, atualização e exclusão; nesta matriz inicial são concedidos ao papel `ATENDENTE`. A matriz poderá evoluir quando os fluxos e endpoints forem detalhados, mantendo o princípio de privilégio mínimo.

## Consequências

### Positivas

- Cada método de controller declara e verifica uma permissão legível e específica no próprio ponto de entrada.
- Papéis representam responsabilidades operacionais e scopes representam ações autorizadas.
- A gestão de acesso permanece separada dos agregados e casos de uso do domínio.
- A estrutura permite revisar as permissões concedidas sem editar contas individualmente.

### Custos e cuidados

- Cada novo método de controller precisa declarar `@Secured`, e seu scope precisa ser associado aos papéis adequados quando aplicável.
- Alterações de papel ou de seus scopes afetam tokens emitidos anteriormente até que expirem; por isso os tokens terão validade curta.
- A emissão inicial da conta administrativa e a rotação da chave JWT precisam ser operáveis sem expor segredos.
- A identidade do cliente para consulta e decisão de orçamento permanece fora desta decisão.
- Testes devem cobrir autenticação, autorização por scope, ausência de permissão, conta desativada e rotas públicas.

## Alternativas consideradas

- **Papéis diretamente em cada endpoint:** descartada por misturar categorias de pessoas com permissões específicas e dificultar a composição de acesso.
- **Scopes diretamente atribuídos a cada conta:** descartada por criar concessões excepcionais difíceis de auditar e revisar.
- **Autorização dentro dos casos de uso ou agregados:** descartada porque acoplaria regras de acesso do transporte às regras de negócio e ao núcleo hexagonal.
- **Uma role única de administrador para todas as operações:** descartada por não refletir as responsabilidades distintas de atendimento, mecânica e estoque.

## Evoluções ainda pendentes

- Definir identidade e autorização para consulta da OS e decisões de orçamento pelo cliente; o scope `cliente:decidir-orcamento` ainda não é concedido a nenhum papel.
- Definir política operacional de rotação e recuperação da chave de assinatura.
