# ADR-006 - Autorização baseada em papéis e escopos

- **Data:** 21/12/2026
- **Status:** Aceita
- **Relacionada:** [ADR-002 - Adoção de arquitetura hexagonal](ADR-002-adocao-arquitetura-hexagonal.md), [ADR-004 - Migrações de banco de dados](ADR-004-migracoes-banco-de-dados.md), [ADR-007 - Notificações do cliente por SSE](ADR-007-notificacoes-cliente-sse.md)

## Contexto

As APIs da oficina precisam autenticar contas de acesso e restringir operações conforme suas responsabilidades. Os atores do domínio são atendente, mecânico, estoquista e cliente. O atendente cuida do recebimento e entrega; o mecânico conduz diagnóstico e execução; o estoquista mantém saldo e atende pendências e pedidos de compra.

A aplicação segue arquitetura hexagonal: as regras operacionais ficam no domínio e nos casos de uso; HTTP e persistência são adaptadores. Autorização não deve introduzir dependências de segurança, HTTP ou banco no domínio nem nos casos de uso.

O cliente toma decisões sobre o orçamento, consulta suas OS e acompanha as mudanças de OS e Serviços da OS. Para limitar essas operações às informações do próprio cliente, sua identidade autenticada precisa estar vinculada ao cadastro de Cliente.

## Decisão

Adotar **controle de acesso baseado em papéis e escopos** (RBAC). Cada conta terá um ou mais papéis; cada papel concede um conjunto de escopos. Não haverá concessão de escopos diretamente à conta, pois isso dificulta revisar e manter as permissões efetivas de cada pessoa.

Os papéis iniciais serão `ADMINISTRADOR`, `ATENDENTE`, `MECANICO`, `ESTOQUISTA` e `CLIENTE`. As permissões serão expressas em escopos nomeados por recurso e ação, como `cliente:consultar`, `ordem:diagnosticar` e `estoque:registrar-entrada`. A matriz papel-escopo deve conceder somente as ações necessárias às responsabilidades definidas no domínio. `ADMINISTRADOR` administra contas e papéis; não recebe automaticamente permissões operacionais apenas por ser administrador. A operação de cadastro de cliente pelo atendente também cria uma Conta com papel `CLIENTE`, vinculada ao Cliente cadastrado.

O login emitirá um JWT assinado, com o nome de usuário normalizado no campo `sub`, papéis, escopos efetivos e validade curta. A API validará assinatura, emissor e expiração e usará os escopos como permissões. As credenciais serão armazenadas com hash BCrypt. Senhas e chaves de assinatura serão fornecidas por configuração segura do ambiente, nunca por migrações ou valores padrão no código.

Todas as contas começam com uma senha inicial e devem alterá-la no primeiro acesso, inclusive a conta administrativa provisionada na inicialização. A autenticação sinaliza a troca obrigatória; enquanto ela estiver pendente, a conta só pode executar a operação de alteração da própria senha.

A autenticação e autorização HTTP ficarão no adaptador de entrada, com Spring Security. Cada método de controller declarará seu escopo com `@Secured`; a configuração HTTP manterá apenas as rotas públicas explicitamente listadas, exigirá autenticação para a API e negará os demais caminhos. A decisão de orçamento usa `cliente:decidir-orcamento`, concedido ao papel `CLIENTE`. A consulta individual da OS e a assinatura das notificações usam permissões próprias e também verificam se a OS pertence ao Cliente vinculado à Conta autenticada. O adaptador de segurança poderá depender das portas da aplicação; o domínio e os casos de uso não dependerão dele.

As contas, papéis e escopos serão persistidos pelo adaptador JDBC, separados dos agregados operacionais. As migrações criam a estrutura e os papéis/escopos conhecidos, sem incluir credenciais. A primeira conta administrativa será provisionada por um fluxo controlado de inicialização/configuração, protegido para executar somente quando ainda não houver administrador.

As rotas administrativas de clientes, veículos, catálogo, OS, estoque e pedidos de compra exigirão escopos conforme a operação. A Conta `CLIENTE` acessa somente suas consultas, decisões de orçamento e notificações; o identificador do Cliente é resolvido a partir da Conta autenticada, sem confiar em um identificador de cliente enviado pela requisição.

## Matriz inicial de responsabilidades

| Papel | Scopes funcionais iniciais |
| --- | --- |
| `ADMINISTRADOR` | `conta:criar`, `conta:consultar`, `conta:alterar-propria-senha` |
| `ATENDENTE` | `conta:alterar-propria-senha`, `cliente:cadastrar`, `cliente:consultar`, `cliente:atualizar`, `cliente:excluir`, `veiculo:cadastrar`, `veiculo:consultar`, `veiculo:atualizar`, `veiculo:excluir`, `ordem:receber`, `ordem:consultar`, `ordem:priorizar`, `ordem:registrar-entrega`, `ordem:encerrar`, `servico:cadastrar`, `servico:consultar`, `servico:atualizar`, `servico:excluir` |
| `MECANICO` | `conta:alterar-propria-senha`, `estoque:listar`, `ordem:consultar`, `ordem:diagnosticar`, `ordem:executar`, `ordem:finalizar` |
| `ESTOQUISTA` | `conta:alterar-propria-senha`, `estoque:cadastrar`, `estoque:consultar`, `estoque:atualizar`, `estoque:excluir`, `estoque:registrar-entrada`, `pedido-compra:consultar`, `pedido-compra:gerar`, `pedido-compra:registrar-recebimento` |
| `CLIENTE` | `conta:alterar-propria-senha`, `cliente:decidir-orcamento`, `ordem:consultar-propria`, `notificacao:acompanhar` |

As operações de manutenção do catálogo de serviços têm escopos próprios de consulta, criação, atualização e exclusão; nesta matriz inicial são concedidos ao papel `ATENDENTE`. A matriz poderá evoluir quando os fluxos e endpoints forem detalhados, mantendo o princípio de privilégio mínimo.

O escopo `estoque:listar` permite ao mecânico consultar a lista de itens e seus saldos. O escopo `estoque:consultar` mantém o acesso do estoquista à lista, aos detalhes e aos vínculos de cada item; a listagem isolada não concede essas outras operações.

## Consequências

### Positivas

- Cada método de controller declara e verifica uma permissão legível e específica no próprio ponto de entrada.
- Papéis representam responsabilidades operacionais e escopos representam ações autorizadas.
- A gestão de acesso permanece separada dos agregados e casos de uso do domínio.
- A estrutura permite revisar as permissões concedidas sem editar contas individualmente.
- A conta do cliente autentica suas consultas, decisões e notificações, com verificação de propriedade da OS além do escopo.

### Custos e cuidados

- Cada novo método de controller precisa declarar `@Secured`, e seu escopo precisa ser associado aos papéis adequados quando aplicável.
- Alterações de papel ou de seus escopos afetam tokens emitidos anteriormente até que expirem; por isso os tokens terão validade curta.
- A emissão inicial da conta administrativa e a rotação da chave JWT precisam ser operáveis sem expor segredos.
- Uma conta com troca de senha obrigatória não pode executar as demais operações até concluir a alteração.
- Testes devem cobrir autenticação, autorização por escopo, ausência de permissão, conta desativada e rotas públicas.

## Alternativas consideradas

- **Papéis diretamente em cada endpoint:** descartada por misturar categorias de pessoas com permissões específicas e dificultar a composição de acesso.
- **Scopes diretamente atribuídos a cada conta:** descartada por criar concessões excepcionais difíceis de auditar e revisar.
- **Autorização dentro dos casos de uso ou agregados:** descartada porque acoplaria regras de acesso do transporte às regras de negócio e ao núcleo hexagonal.
- **Uma role única de administrador para todas as operações:** descartada por não refletir as responsabilidades distintas de atendimento, mecânica e estoque.

## Rotação e recuperação da chave de assinatura

A variável `SEGREDO_JWT` contém a chave ativa, usada para assinar novos tokens. `SEGREDO_JWT_ANTERIOR` é opcional e habilita validação com duas chaves durante uma rotação planejada. Ambas são Base64, devem representar pelo menos 32 bytes e são fornecidas exclusivamente por configuração protegida do ambiente. A aplicação falha ao iniciar se a chave ativa estiver ausente ou inválida; mensagens de erro não incluem os valores.

Os tokens emitidos durante a rotação mantêm a validade curta já configurada (15 minutos por padrão). Para uma rotação sem interrupção entre instâncias, a transição ocorre em duas fases: primeiro todas as instâncias recebem `ativa=O` e `anterior=N`, continuando a emitir com `O` enquanto aceitam ambas; depois todas passam para `ativa=N` e `anterior=O`. Após a última instância deixar de emitir com `O`, aguarda-se a maior validade configurada antes de remover `O` da lista aceita. Tokens são stateless e não são renovados automaticamente.

Em suspeita de comprometimento, a chave comprometida nunca ocupa a configuração de anterior. O operador gera uma chave nova, drena ou para todas as instâncias que ainda aceitam a comprometida, configura apenas a chave nova, reinicia o conjunto e mantém o tráfego bloqueado até confirmar a retirada em todas as instâncias. Isso revoga os tokens antigos e exige novo login. Se não for possível retirar a chave de todas as instâncias de forma coordenada, a aplicação não deve receber tráfego durante a recuperação.

Testes cobrem a chave ativa e a anterior, expiração, chave ausente/inválida e recuperação após comprometimento. A configuração de ambiente local fica em `infra/local/.local`, ignorado pelo Git; em ambientes não locais, use o gerenciador de segredos do ambiente.
