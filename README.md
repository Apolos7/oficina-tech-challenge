# Sistema de Gestão de Oficina Mecânica - Tech Challenge

## Objetivo do projeto

## Descrição resumida da solução

## Arquitetura utilizada

## Tecnologias utilizadas

## Pré-requisitos

- JDK 27. Opcionalmente, use o [SDKMAN!](https://sdkman.io/) para instalar e selecionar o Java do projeto.
- Acesso à internet para baixar as dependências do Maven na primeira execução. O projeto inclui o Maven Wrapper, portanto não é necessário instalar o Maven separadamente.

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

## Instruções para execução dos testes

## Documentação da API

## Decisão e justificativa do banco de dados

## Autenticação e credenciais de demonstração

## Estrutura dos principais diretórios

## Documentação DDD

## Vídeo da entrega
