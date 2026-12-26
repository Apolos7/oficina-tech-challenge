# Sistema de Gestão de Oficina Mecânica - Tech Challenge

## Objetivo do projeto

Desenvolver o MVP de um sistema de atendimento e execução de serviços para uma oficina mecânica, como parte da Fase 1 do Tech Challenge de Software Architecture.

## Descrição resumida da solução

O sistema pretende apoiar o cadastro de clientes, veículos, serviços, peças e insumos, além da criação e do acompanhamento de ordens de serviço (OS). O escopo inclui geração e aprovação de orçamentos, controle de estoque, autorização de reparos adicionais e consulta do andamento pelo cliente.

O fluxo principal previsto para a OS é: **Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue**. A [matriz de transições](docs/matriz-transicoes-os.md) reúne as regras consolidadas, e os assuntos que ainda aguardam decisão estão em [Pontos em aberto](docs/pontos-abertos.md).

O projeto está em fase inicial. O cadastro e a consulta de clientes estão disponíveis por API; os casos de uso de veículos estão disponíveis por portas de aplicação.

## Arquitetura utilizada

O time adotou arquitetura hexagonal em um back-end monolítico. A proposta separa o domínio e os casos de uso dos adaptadores de entrada e saída, mantendo as regras de negócio independentes de frameworks e infraestrutura. Os pacotes iniciais estão definidos e testes de arquitetura verificam a direção das dependências. Os componentes de negócio e os adaptadores serão implementados nos próximos incrementos.

A decisão está descrita na [ADR de arquitetura](docs/adr/ADR-002-adocao-arquitetura-hexagonal.md) e na [RFC-001](docs/rfc/RFC-001-arquitetura-hexagonal.md).

Os [diagramas C4 da Gestão da Oficina](docs/arquitetura/c4/README.md) mostram a arquitetura da solução, seus usuários, contêineres e componentes.

## Tecnologias utilizadas

- **Java 27**.
- **Spring Boot 4.2.0** para a aplicação.
- **Maven Wrapper**, com distribuição Maven 3.10.1, para build e testes.
- **Docker**, com um `Dockerfile` para o build da aplicação.
- **PostgreSQL 19** e **Flyway Community** para persistência e versionamento do esquema.

A escolha de linguagem e framework está registrada na [ADR-001](docs/adr/ADR-001-definicao-linguagem-framework.md).

## Pré-requisitos

- Docker com Compose para executar o ambiente completo ou o banco local.
- Para executar a aplicação ou os testes fora de contêiner, JDK 27 configurado no `JAVA_HOME`. Opcionalmente, use o [SDKMAN!](https://sdkman.io/) para instalar e selecionar o Java do projeto.
- Acesso às imagens Docker e às dependências Maven na primeira execução. Não é necessário instalar Maven separadamente.

### Configurando o Java com SDKMAN! no Linux

1. Caso ainda não tenha o SDKMAN!, instale-o seguindo a [documentação oficial](https://sdkman.io/install/):

   ```bash
   curl -s "https://get.sdkman.io" | bash
   source "$HOME/.sdkman/bin/sdkman-init.sh"
   ```

2. Na pasta `oficina-tech-challenge`, instale e ative a versão definida no arquivo `.sdkmanrc`:

   ```bash
   sdk env install
   sdk env
   java -version
   ./mvnw -version
   ```

   O arquivo seleciona o JDK 27 da distribuição Eclipse Temurin. A ativação vale para o terminal atual; execute `sdk env` novamente em novos terminais. Confira se tanto o Java quanto o Maven Wrapper mostram a versão 27. Caso o identificador não esteja disponível para sua plataforma, consulte `sdk list java`.

## Instruções para execução local

Na raiz do projeto, crie o arquivo de configuração local a partir do exemplo e ajuste os valores se necessário:

```bash
cp infra/local/.local.example infra/local/.local
```

O arquivo `infra/local/.local` é ignorado pelo Git e contém as configurações compartilhadas pelo banco, pela aplicação e pelas migrations. Os valores de exemplo são exclusivos para desenvolvimento local. Escreva os valores de forma compatível com Bash e Docker Compose e carregue apenas arquivos confiáveis, pois `source` executa seu conteúdo no shell.

Preencha `SEGREDO_JWT` com uma chave aleatória codificada em Base64, com pelo menos 32 bytes antes da codificação. Por exemplo, `openssl rand -base64 32` gera um valor para desenvolvimento local. Para provisionar a primeira conta administrativa na inicialização, preencha também `USUARIO_ADMINISTRADOR_INICIAL` e `SENHA_ADMINISTRADOR_INICIAL`; a senha deve ter pelo menos 12 caracteres. Essas duas variáveis podem ser removidas do arquivo depois que a conta for criada.

### Aplicação e banco com Docker Compose

Inicie a aplicação e o PostgreSQL a partir da raiz do projeto:

```bash
docker compose --env-file infra/local/.local -f infra/local/compose.yaml up -d --build
docker compose --env-file infra/local/.local -f infra/local/compose.yaml logs -f aplicacao
```

O Compose aguarda o PostgreSQL ficar saudável antes de iniciar a aplicação. O Flyway aplica as migrations durante a inicialização; aguarde a mensagem de inicialização concluída nos logs antes de acessar `http://localhost:8080/v3/api-docs` ou `http://localhost:8080/swagger-ui/index.html`. Se `APP_PORT` for alterada em `infra/local/.local`, use a porta configurada. A aplicação e o banco são publicados apenas no endereço local. Dentro da rede do Compose, a aplicação conecta ao host `postgres` na porta 5432; `DATABASE_PORT` é a porta do banco no computador.

Para parar os serviços, preservando os dados do banco:

```bash
docker compose --env-file infra/local/.local -f infra/local/compose.yaml down
```

O volume `postgres-data` é mantido no `down` comum; o PostgreSQL aplica usuário, senha e nome do banco somente na criação do volume. Alterar essas variáveis depois não modifica um banco existente.

### Aplicação executada no computador

Como alternativa, carregue as variáveis e inicie somente o PostgreSQL, aguardando o healthcheck:

```bash
set -a
source infra/local/.local
set +a
docker compose --env-file infra/local/.local -f infra/local/compose.yaml up -d --wait postgres
```

Repita o carregamento das variáveis em novos terminais ou após alterar o arquivo. O PostgreSQL fica acessível somente no endereço local e na porta `DATABASE_PORT`. O volume `postgres-data` preserva os dados entre reinicializações. As variáveis de inicialização do PostgreSQL são aplicadas na criação do volume; alterar usuário, senha ou nome do banco depois disso não modifica o banco existente.

A aplicação usa `DATABASE_URL` (URL JDBC), `DATABASE_USERNAME` e `DATABASE_PASSWORD`, que devem estar presentes no ambiente de execução. O exemplo monta a URL a partir de `DATABASE_PORT` e `DATABASE_NAME`; mantenha esses valores coerentes caso ajuste o arquivo. Para outros ambientes, configure essas variáveis e armazene credenciais em um mecanismo de segredos apropriado.

Por enquanto, o Flyway valida e aplica automaticamente as migrations pendentes durante a inicialização da aplicação. Se a conexão, a validação ou uma migration falhar, a inicialização falha. Para consultar ou executar migrations manualmente no checkout correspondente à versão da aplicação, configure também as variáveis usadas pelo plugin do Flyway:

```bash
export FLYWAY_URL="$DATABASE_URL"
export FLYWAY_USER="$DATABASE_USERNAME"
export FLYWAY_PASSWORD="$DATABASE_PASSWORD"
./mvnw flyway:info
./mvnw flyway:migrate
./mvnw flyway:validate
```

O plugin aplica os arquivos de `src/main/resources/db/migration` e permite execução fora de ordem conforme a ADR-004. Migrações já aplicadas em ambiente compartilhado são imutáveis; correções exigem novos arquivos. Para criar uma migration vazia no Linux (requer `flock`):

```bash
bash scripts/criar-migration.sh criarTabelaExemplo
```

O Flyway 12.11.0 avisa que sua última versão de PostgreSQL oficialmente verificada é a 18. A migration mínima foi testada com PostgreSQL 19; mantenha essa compatibilidade sob avaliação ao adicionar migrations.

O controle administrativo de migrações e o bloqueio automático de tráfego ainda não estão implementados. O processo de implantação deve aguardar a inicialização bem-sucedida antes de liberar tráfego e impedir sua liberação em caso de falha. A compatibilidade com versões anteriores e a recuperação exigem planejamento próprio, conforme a ADR-004.

Inicie a aplicação; as migrations serão aplicadas antes da conclusão da inicialização:

```bash
./mvnw spring-boot:run
```

A API de clientes permite cadastrar e consultar por CPF ou CNPJ. O cadastro exige nome e e-mail; o telefone é opcional e, quando informado, deve conter exatamente 11 dígitos, sem pontuação. CPF e CNPJ são armazenados sem pontuação; o domínio normaliza os formatos aceitos para busca antes de validar os dígitos no novo cadastro.

A API cadastra, consulta e atualiza veículos vinculados a clientes. A placa segue os formatos tradicional ou Mercosul, com letras maiúsculas e sem separadores; sua unicidade é garantida no PostgreSQL.

`DELETE /api/clientes/{id}` exclui um cliente sem veículos, OS nem conta; `DELETE /api/clientes/{clienteId}/veiculos/{veiculoId}` exclui um veículo do cliente sem OS. Cadastros vinculados retornam `409`, e veículos devem ser excluídos separadamente antes do cliente. O cadastro atual cria uma conta vinculada e ainda não há operação de remoção da conta, portanto esses clientes não podem ser excluídos pela API enquanto o vínculo existir. As operações exigem, respectivamente, os escopos `cliente:excluir` e `veiculo:excluir` do atendente.

A validação aceita e-mail não citado com caracteres ASCII e domínio com pelo menos dois rótulos; ela não confirma a existência da caixa postal. A inserção de um novo cliente recusa agregados que já contenham veículos; os veículos são cadastrados posteriormente para um cliente existente.

Para criar e executar a imagem definida no `Dockerfile`:

```bash
docker build -t oficina .
docker run --rm --network host -e DATABASE_URL -e DATABASE_USERNAME -e DATABASE_PASSWORD oficina
```

## Instruções para execução dos testes

Os testes unitários usam o sufixo `Test`; os testes de integração usam `IT`. Eles podem permanecer nos pacotes atuais em `src/test/java`.

Execute somente os testes unitários com:

```bash
./mvnw test
```

Para executar também os testes de integração:

```bash
./mvnw verify
```

O Surefire executa classes `*Test.java` durante a fase `test`. O Failsafe executa classes `*IT.java` durante `integration-test` e verifica os resultados em `verify`.

O mesmo `./mvnw verify` também gera a cobertura JaCoCo usando os dados dos testes unitários e de integração. A cobertura mínima de linhas é de 80% em cada um dos dois domínios críticos: `br.com.fiap.oficina.domain` e `br.com.fiap.oficina.application`. O build falha quando qualquer um dos limites não é atingido. Não há exclusões de classes nesses pacotes.

O relatório HTML por classe e pacote fica em `target/site/jacoco/index.html`; o relatório XML, em `target/site/jacoco/jacoco.xml`. A página inicial mostra a métrica de linhas cobertas e perdidas por pacote, permitindo conferir separadamente os dois domínios críticos. Os arquivos são gerados em `target/` e não devem ser versionados. O workflow de testes publica ambos junto aos relatórios de testes.

O workflow **Testes** executa `./mvnw -B verify` em cada push e na abertura, reabertura ou atualização de pull requests, inclusive de forks. Para investigar uma falha, abra a verificação **Testes completos** no PR ou a execução na aba Actions e consulte os logs e o artefato `relatorios-testes`, quando disponível. Após a correção, um novo push dispara outra execução.

Para impedir o merge com testes pendentes ou com falha, um administrador deve manter **Testes completos** como verificação obrigatória no ruleset de proteção da `main`. A aprovação do PR e as demais regras de proteção continuam necessárias; a configuração do workflow por si só não bloqueia o merge.

Os testes usam H2 em memória, incluindo os testes de integração e de migrations. Não é necessário iniciar o PostgreSQL nem carregar `DATABASE_URL`, `DATABASE_USERNAME` ou `DATABASE_PASSWORD` para executá-los. O PostgreSQL continua sendo o banco da aplicação; H2 é usado apenas no escopo de testes. Os testes de migrations verificam execução fora de ordem, checksum alterado, falha de SQL e conflito de versões, usando arquivos temporários próprios sem modificar as migrations da aplicação.

## Análise de vulnerabilidades

A análise reproduzível usa Trivy `0.77.0`, executado em container para não exigir instalação local do scanner. O script constrói a imagem da aplicação, analisa vulnerabilidades nas dependências Maven e nos pacotes da imagem final, e grava JSON por escopo e um resumo Markdown em `target/security/`. Achados são reportados para triagem; a execução só falha por erro da análise, não pela presença de vulnerabilidades.

Pré-requisitos: Docker com daemon disponível, Bash, Python 3 e acesso à internet para baixar as imagens, dependências Maven e a base de vulnerabilidades do Trivy. Execute no commit que representa a entrega:

```bash
bash scripts/security/scan-vulnerabilities.sh
```

O resumo registra a data UTC, o hash do commit analisado e as contagens por severidade. `dependencies.json` e `application-image.json` preservam os achados detalhados. Para salvar uma cópia versionável em outro diretório, informe-o como primeiro argumento, por exemplo `bash scripts/security/scan-vulnerabilities.sh docs/security`. O workflow executa a mesma análise e publica os arquivos no artefato `relatorios-testes`. Se Docker, os registries ou a base do Trivy estiverem indisponíveis, o resultado é incompleto e precisa ser repetido após recuperar o acesso; não deve ser tratado como análise sem achados.

## Documentação da API

A priorização manual é consultada por `GET /api/ordens-servico/priorizacao`, que retorna `versao` e a lista ordenada `ordens`. Para alterá-la, use `PUT` na mesma rota com `{"versao":0,"ordens":["<uuid-da-os>"]}`. A lista substitui a anterior; uma lista vazia remove todas as prioridades. Use a versão obtida na última consulta: alterações concorrentes retornam `409` e exigem nova consulta. Apenas OS prontas para iniciar execução podem entrar na fila; a priorização é opcional e a OS sai da fila quando sua execução começa.

`GET /api/servicos/{id}/tempo-medio` retorna o UUID do serviço, a quantidade de execuções consideradas e a média em segundos, arredondada a três casas decimais. O tempo é medido entre o início e a conclusão do serviço, incluindo períodos de espera. Somente execuções concluídas com os dois instantes registrados entram no cálculo; dados anteriores sem início conhecido são excluídos. Sem medições, a quantidade é zero e `mediaSegundos` é nulo. Serviço inexistente retorna `404`.

Com a aplicação em execução, acesse `http://localhost:8080/swagger-ui/index.html` para a documentação interativa ou `http://localhost:8080/v3/api-docs` para o documento OpenAPI em JSON.

- `POST /api/clientes` cadastra um cliente e retorna `201` e os dados cadastrados.
- `GET /api/clientes?documento={cpfOuCnpj}` consulta um cliente e retorna `200` ou `404`.
- `PUT /api/clientes/{id}` atualiza nome, e-mail e telefone de um cliente sem alterar seu CPF ou CNPJ; retorna `200`, `400` ou `404`.

Erros da API de clientes usam os campos `status`, `detail` e `code`. As APIs administrativas exigem JWT e escopo compatível com a operação.

O mecânico pode consultar `GET /api/estoque` com o escopo `estoque:listar` para identificar itens e saldos disponíveis. O estoquista também acessa essa lista com `estoque:consultar`, escopo que permite consultar detalhes e vínculos de itens.

O mecânico registra o consumo de um item reservado com `POST /api/ordens-servico/{ordemId}/servicos/{servicoId}/itens/{itemId}/consumo`, usando o escopo `ordem:executar`. O consumo não reduz novamente o saldo, pois a quantidade já foi descontada na reserva. A resposta é `204` quando o registro é realizado; dados inválidos ou operação incompatível com o estado retornam `400` ou `409`.

## Decisão e justificativa do banco de dados

O time aprovou o PostgreSQL 19 como banco principal do monólito, considerando seu modelo relacional, suporte a transações e a experiência da equipe. O contexto e as consequências estão na [ADR-003](docs/adr/ADR-003-adocao-postgresql.md); a estratégia de migrations está na [ADR-004](docs/adr/ADR-004-migracoes-banco-de-dados.md).

## Autenticação e credenciais de demonstração

Configure `SEGREDO_JWT` com uma chave aleatória em Base64 de pelo menos 32 bytes. Para criar a primeira conta administrativa na inicialização, configure também `USUARIO_ADMINISTRADOR_INICIAL` e `SENHA_ADMINISTRADOR_INICIAL` (mínimo de 12 caracteres). Remova essas duas variáveis depois que a conta for provisionada. Toda conta, inclusive a inicial, deve trocar a senha no primeiro acesso; enquanto a troca estiver pendente, só a alteração da própria senha é permitida. Nenhuma senha ou chave padrão é incluída no repositório.

Contas obtêm um token com `POST /api/autenticacao/login`, enviando `nomeUsuario` e `senha`. A resposta contém `tokenAcesso`, `tipoToken`, `validadeEmSegundos`, `papeis`, `escopos` e `trocaSenhaObrigatoria`. Quando esse campo for `true`, o token terá somente o escopo `conta:alterar-propria-senha`; use-o em `PUT /api/contas/senha`, enviando `senhaNova` com ao menos 12 caracteres. A resposta devolve um novo token com os escopos usuais da Conta e `trocaSenhaObrigatoria` igual a `false`. A senha precisa ser diferente da atual. Envie `tokenAcesso` nas chamadas protegidas como `Authorization: Bearer <tokenAcesso>`. O token dura 15 minutos por padrão; configure `VALIDADE_JWT_SEGUNDOS` se o ambiente precisar de outra validade.

Contas administrativas podem ser criadas por `POST /api/administracao/contas`, enviando `nomeUsuario`, `senhaInicial` e `papeis`. A operação exige o escopo `conta:criar` e papéis administrativos cadastrados (`ADMINISTRADOR`, `ATENDENTE`, `MECANICO`, `ESTOQUISTA`). `GET /api/administracao/contas` exige `conta:consultar`. Ao cadastrar um cliente, o atendente também informa `nomeUsuario` e `senhaInicial`; o sistema cria uma Conta vinculada ao Cliente com papel `CLIENTE`. Cada método de controller declara o escopo exigido com `@Secured`; a configuração HTTP exige autenticação para a API. As permissões efetivas vêm dos papéis; não são concedidos escopos diretamente às contas.

O papel `CLIENTE` permite decidir o orçamento e consultar somente as OS vinculadas ao Cliente da Conta autenticada. O fluxo SSE `GET /api/notificacoes`, protegido pelo escopo `notificacao:acompanhar`, entrega eventos novos das OS desse cliente quando muda o status da ordem ou quando um Serviço da OS é incluído, recebe uma decisão, inicia ou conclui sua execução. O fluxo não repete eventos após reconexão; as consultas autenticadas continuam disponíveis para recuperar o estado atual. A decisão de acesso está na [ADR-006](docs/adr/ADR-006-autorizacao-baseada-em-papeis-e-escopos.md) e o canal de notificação na [ADR-007](docs/adr/ADR-007-notificacoes-cliente-sse.md).

Use `Authorization: Bearer <tokenAcesso>` e aceite `text/event-stream`. Os nomes de evento são `STATUS_DA_ORDEM_ALTERADO`, `SERVICO_DA_ORDEM_INCLUIDO`, `DECISAO_ORCAMENTARIA_DO_SERVICO`, `EXECUCAO_DO_SERVICO_INICIADA` e `EXECUCAO_DO_SERVICO_CONCLUIDA`. O JSON inclui `ordemId` e `tipo`; quando o evento se refere a um serviço, inclui `servicoDaOsId` e sua situação orçamentária ou de execução. Mudanças de status incluem `statusOrdem`; eventos de finalização também incluem `formaEncerramento`. Cada conexão recebe somente mudanças confirmadas após sua abertura, e uma reconexão inicia um fluxo novo sem replay.

## Coleção Bruno

A coleção versionável da API fica em [`bruno/`](bruno/README.md). Ela cobre os endpoints atuais, organiza os requests por recurso e inclui ambiente local, autenticação por papel e variáveis de execução para tokens e IDs.

## Estrutura dos principais diretórios

```text
.
├── docs/                 # Requisitos, decisões de arquitetura e documentação DDD
│   ├── adr/              # Decisões de arquitetura
│   ├── ddd/              # Linguagem ubíqua e Event Storming
│   └── rfc/              # Propostas e detalhamento de arquitetura
├── infra/local/          # Compose e exemplo de configuração do ambiente local
├── src/main/java/br/com/fiap/oficina/
│   ├── domain/           # Modelo e regras de negócio
│   ├── application/      # Casos de uso e portas de entrada e saída
│   ├── adapter/          # Adaptadores de entrada e saída
│   └── config/           # Composição e configuração Spring
├── src/test/             # Testes da aplicação
├── Dockerfile            # Build da imagem da aplicação
└── pom.xml               # Configuração Maven do projeto
```

## Documentação DDD e arquitetura

- [Linguagem ubíqua](docs/ddd/linguagem-ubiqua.md)
- [Modelo de domínio](docs/ddd/modelo-de-dominio.md)
- [Pontos em aberto](docs/pontos-abertos.md)
- [Event Storming — imagem final](docs/ddd/event-storming-final.png)
- [Matriz de transições da OS](docs/matriz-transicoes-os.md)
- [Requisitos funcionais](docs/requisitos-funcionais.md)
- [Tech Challenge — Fase 1](docs/fase-1-tech-challenge.md)
- [ADR-006 — Autorização baseada em papéis e escopos](docs/adr/ADR-006-autorizacao-baseada-em-papeis-e-escopos.md)
- [ADR-007 — Notificações do cliente por SSE](docs/adr/ADR-007-notificacoes-cliente-sse.md)

## Vídeo da entrega
