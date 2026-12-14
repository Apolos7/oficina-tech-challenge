# Validação de concorrência e transações no PostgreSQL

Este registro complementa os testes com H2. O teste normal (`mvn verify`) continua usando somente H2; esta validação usa o PostgreSQL 19, banco principal do projeto, para conferir garantias que dependem do bloqueio e das restrições do banco real.

## Estratégia aplicada

- O caso de uso executa alterações relacionadas por uma unidade de trabalho Spring baseada em `TransactionTemplate`.
- Os repositórios carregam as raízes com `SELECT ... FOR UPDATE`. As operações de OS e estoque seguem a ordem OS → Item de Estoque; ao liberar vários itens, os agregados de estoque são bloqueados pela ordem do UUID.
- A reserva altera a quantidade disponível dentro da mesma transação que persiste o estado do Item do Serviço. Se outra OS obtém o último saldo, a próxima encontra saldo insuficiente e registra a quantidade integral como pendência.
- A geração de pedido de compra também bloqueia as raízes e a unicidade do UUID do Item do Serviço no banco impede dois pedidos para a mesma necessidade.
- Chaves estrangeiras compostas garantem que a pendência e o pedido pertençam ao mesmo Item de Estoque referenciado pelo Item do Serviço.

## Cenários executados

| Cenário | Garantia observada |
| --- | --- |
| Duas OS tentam reservar simultaneamente a última unidade | Uma reserva; a outra fica pendente; o saldo não fica negativo. |
| Duas operações geram compra para a mesma pendência | Uma geração é aceita; não há pedido duplicado. |
| Falha ao persistir o estoque durante o recebimento | A alteração anterior da OS também sofre rollback; Item do Serviço, pendência e pedido mantêm seus estados anteriores. |

## Como executar

Suba uma instância PostgreSQL 19 de teste ou use a instância local já configurada. Para uma instância descartável com Docker:

```bash
docker run --rm -d --name oficina-postgres-it \
  -e POSTGRES_DB=oficina_test \
  -e POSTGRES_USER=oficina_test \
  -e POSTGRES_PASSWORD=local-only-test \
  -p 127.0.0.1:54329:5432 postgres:19
```

Configure as variáveis usadas pela aplicação e ative o perfil que inclui `ConcorrenciaPostgresIT`:

```bash
export DATABASE_URL=jdbc:postgresql://localhost:54329/oficina_test
export DATABASE_USERNAME=oficina_test
export DATABASE_PASSWORD=local-only-test
./mvnw -Ppostgres-integration verify
```

O perfil `postgres-integration` executa os ITs H2 e os testes específicos do PostgreSQL. Sem esse perfil, `mvn verify` não seleciona a classe PostgreSQL e não exige banco ou credenciais externos. Ao terminar, pare a instância descartável com `docker stop oficina-postgres-it`.

## Resultado desta validação

Em 14/12/2026, `mvn -Djava.version=25 -Dmaven.compiler.release=25 -Ppostgres-integration clean verify` passou contra o container `postgres:19`:

- 61 testes unitários: 0 falhas, 0 erros.
- 39 testes de integração: 0 falhas, 0 erros — 36 com H2 e 3 com PostgreSQL 19.
- `git diff --check`: sem erros.

O Flyway aplicou e validou as cinco migrations no PostgreSQL 19. Ele registrou um aviso de que a versão mais recente verificada pelo Flyway era PostgreSQL 18; não houve falha de validação ou execução das migrations.
