# Sistema de Gestão de Oficina Mecânica - Tech Challenge

## Objetivo do projeto

Desenvolver o MVP de um sistema de atendimento e execução de serviços para uma oficina mecânica, como parte da Fase 1 do Tech Challenge de Software Architecture.

## Descrição resumida da solução

O sistema pretende apoiar o cadastro de clientes, veículos, serviços, peças e insumos, além da criação e do acompanhamento de ordens de serviço (OS). O escopo inclui geração e aprovação de orçamentos, controle de estoque, autorização de reparos adicionais e consulta do andamento pelo cliente.

O fluxo principal previsto para a OS é: **Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue**. A matriz completa de transições e os casos em aberto ainda precisam de validação pelo time.

O projeto está em fase inicial: há uma aplicação Spring Boot básica e um teste de inicialização. Os fluxos de negócio e as APIs ainda serão implementados.

## Arquitetura utilizada

O time adotou arquitetura hexagonal em um back-end monolítico. A proposta separa o domínio e os casos de uso dos adaptadores de entrada e saída, mantendo as regras de negócio independentes de frameworks e infraestrutura. Os pacotes iniciais estão definidos e testes de arquitetura verificam a direção das dependências. Os componentes de negócio e os adaptadores serão implementados nos próximos incrementos.

A decisão está descrita na [ADR de arquitetura](docs/adr/ADR-002-adocao-arquitetura-hexagonal.md) e na [RFC-001](docs/rfc/RFC-001-arquitetura-hexagonal.md).

## Tecnologias utilizadas

- **Java 27**.
- **Spring Boot 4.2.0** para a aplicação.
- **Maven Wrapper**, com distribuição Maven 3.10.1, para build e testes.
- **Docker**, com um `Dockerfile` para o build da aplicação.

A escolha de linguagem e framework está registrada na [ADR-001](docs/adr/ADR-001-definicao-linguagem-framework.md).

## Pré-requisitos

- JDK 27 configurado no `JAVA_HOME`. Opcionalmente, use o [SDKMAN!](https://sdkman.io/) para instalar e selecionar o Java do projeto.
- Acesso às dependências Maven e à distribuição usada pelo Maven Wrapper na primeira execução. Não é necessário instalar Maven separadamente.
- Docker, caso queira criar a imagem da aplicação.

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

Na raiz do projeto, inicie a aplicação com:

```bash
./mvnw spring-boot:run
```

A aplicação atual é a estrutura inicial do projeto e ainda não expõe os fluxos de negócio. O ambiente completo com `docker-compose.yml` ainda precisa ser preparado.

Para criar e executar a imagem definida no `Dockerfile`:

```bash
docker build -t oficina .
docker run --rm oficina
```

## Instruções para execução dos testes

Na raiz do projeto, execute:

```bash
./mvnw test
```

## Documentação da API

## Decisão e justificativa do banco de dados

O time aprovou o PostgreSQL 19 como banco principal do monólito, considerando seu modelo relacional, suporte a transações e a experiência da equipe. O banco ainda não está configurado na aplicação. O contexto e as consequências estão na [ADR-003](docs/adr/ADR-003-adocao-postgresql.md).

## Autenticação e credenciais de demonstração

## Estrutura dos principais diretórios

```text
.
├── docs/                 # Requisitos, decisões de arquitetura e documentação DDD
│   ├── adr/              # Decisões de arquitetura
│   ├── ddd/              # Linguagem ubíqua e Event Storming
│   └── rfc/              # Propostas e detalhamento de arquitetura
├── infra/                # Reservado para arquivos de infraestrutura
├── src/main/java/br/com/fiap/oficina/
│   ├── domain/           # Modelo e regras de negócio
│   ├── application/      # Casos de uso e portas de entrada e saída
│   ├── adapter/          # Adaptadores de entrada e saída
│   └── config/           # Composição e configuração Spring
├── src/test/             # Testes da aplicação
├── Dockerfile            # Build da imagem da aplicação
└── pom.xml               # Configuração Maven do projeto
```

## Documentação DDD

- [Linguagem ubíqua](docs/ddd/linguagem-ubiqua.md)
- [Modelo de domínio](docs/ddd/modelo-de-dominio.md)
- [Pontos em aberto](docs/pontos-abertos.md)
- [Event Storming — imagem final](docs/ddd/event-storming-final.png)
- [Matriz de transições da OS](docs/matriz-transicoes-os.md)
- [Requisitos funcionais](docs/requisitos-funcionais.md)
- [Tech Challenge — Fase 1](docs/fase-1-tech-challenge.md)

## Vídeo da entrega
