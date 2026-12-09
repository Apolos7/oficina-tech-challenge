# ADR-004 - Migrações de banco de dados com Flyway

- **Data:** 03/12/2026
- **Status:** Aceita; implementação em etapas
- **Relacionada:** [ADR-002 - Adoção de arquitetura hexagonal](ADR-002-adocao-arquitetura-hexagonal.md) e [ADR-003 - Adoção do PostgreSQL](ADR-003-adocao-postgresql.md)

## Contexto

O esquema PostgreSQL precisará evoluir junto com a aplicação e manter um histórico verificável das alterações aplicadas em cada ambiente. Alterações desenvolvidas em branches diferentes podem chegar em uma ordem diferente daquela em que foram criadas.

O processo de entrega precisa consultar e executar migrações antes de liberar uma nova versão para tráfego. Também precisa apoiar o retorno a uma versão anterior da aplicação, considerando a compatibilidade dessa versão com o esquema e os dados existentes.

## Decisão

Adotar o **Flyway Community** integrado ao Spring Boot para controlar migrações SQL versionadas. Os arquivos ficarão em `src/main/resources/db/migration` e serão distribuídos no artefato da aplicação. O Flyway registrará as execuções na tabela de histórico de esquema do banco.

Habilitar `outOfOrder`. Uma migração ainda não aplicada poderá ser executada mesmo quando sua versão for anterior à de outra migração já aplicada. Por exemplo, se `V2026.12.03.10.30.00__criarCliente.sql` e `V2026.12.03.12.00.00__criarVeiculo.sql` já tiverem sido executadas, uma migração pendente `V2026.12.03.11.00.00__adicionarContato.sql` poderá ser aplicada posteriormente. O histórico preservará a ordem efetiva de execução e indicará que a migração foi aplicada fora de ordem.

Essa opção não recria o passado nem resolve dependências entre scripts. Na revisão, o time deve verificar que a migração funciona tanto em um banco criado do zero, seguindo a ordem das versões, quanto em um banco que já recebeu as migrações mais recentes. Uma migração que dependa de uma alteração ainda indisponível precisa ter suas dependências e seu plano de implantação ajustados.

### Criação e manutenção das migrações

Um script de criação receberá uma descrição em `lowerCamelCase` e gerará um arquivo vazio com o padrão `Vyyyy.MM.dd.HH.mm.ss__descricao.sql`. A versão será composta pela data e hora em UTC, com precisão de segundos. Por exemplo, `V2026.05.05.09.18.02__createTableScope.sql` corresponde a 5 de maio de 2026, às 9h18min02s em UTC.

O script deve validar a descrição e recusar a criação quando a versão gerada já existir. A criação do arquivo não deve sobrescrever outro arquivo, inclusive em chamadas concorrentes. Antes da integração de branches, o time também deve verificar a unicidade das versões.

Após uma migração ser aplicada em qualquer ambiente compartilhado, seu conteúdo e sua versão devem permanecer imutáveis. Uma alteração necessária será registrada em uma nova migração. A validação do Flyway verificará a correspondência entre os scripts disponíveis e os registros de execução, incluindo seus checksums.

### Execução e controle administrativo

Temporariamente, o Spring Boot executa o Flyway na inicialização, valida o histórico e aplica migrations pendentes. Falhas de conexão, validação ou execução impedem a inicialização. O processo de entrega deve aguardar a inicialização bem-sucedida antes de liberar tráfego. A execução usa as migrations empacotadas no artefato e mantém `outOfOrder` habilitado.

Como evolução planejada, a aplicação disponibilizará operações administrativas para consultar o estado e controlar a execução, e a execução automática será revista. A inicialização dessas operações, incluindo sua autenticação e autorização, não poderá depender de tabelas ou estruturas que ainda precisam ser migradas. Os endpoints protegidos e o bloqueio de tráfego permanecem pendentes. O plugin Maven também está disponível para operações manuais; ele utiliza os scripts do checkout, que deve corresponder exatamente ao artefato implantado.

O contrato a detalhar na implementação terá as seguintes operações administrativas, protegidas por JWT e por autorização específica para gerenciamento de migrações:

| Operação | Finalidade |
| --- | --- |
| Consultar estado | Apresentar histórico, versões aplicadas, pendentes, executadas fora de ordem e falhas conhecidas. |
| Validar | Verificar a consistência entre os arquivos disponíveis e o histórico do banco e informar o resultado. |
| Executar migrações | Acionar `migrate` para as migrações pendentes disponíveis no artefato e informar o resultado e as versões afetadas. |
| Consultar recuperação | Apresentar o estado do banco e os passos declarados para retornar à versão anterior da aplicação ou aplicar uma correção. |

As respostas não devem expor credenciais nem o conteúdo dos scripts SQL. A implementação deverá registrar o resultado das operações e tratar falhas sem informar sucesso. Em caso de solicitações concorrentes, deverá respeitar o mecanismo de bloqueio do Flyway e informar o resultado de cada solicitação.

### Rollout administrativo planejado

O fluxo abaixo depende das operações administrativas ainda não implementadas. Enquanto elas não estiverem disponíveis, as migrations são executadas na inicialização, e o processo de entrega deve aguardar seu sucesso antes de liberar tráfego.

1. Disponibilizar o artefato da nova versão com as migrações necessárias, mantendo o tráfego de negócio bloqueado para essa versão.
2. Consultar o estado do banco e validar o histórico com os arquivos disponíveis no artefato.
3. Acionar a execução das migrações pendentes e verificar seu resultado. Uma versão anterior ainda pendente poderá ser aplicada fora de ordem.
4. Consultar e validar novamente o estado. Liberar o tráfego somente quando as migrações exigidas estiverem aplicadas e a validação for bem-sucedida.

Se houver falha, o rollout permanece bloqueado até o diagnóstico e a correção. A disponibilidade do endpoint administrativo deve permitir a inspeção do estado mesmo quando o esquema de negócio estiver pendente ou incompatível com a nova versão.

### Rollback e recuperação

As alterações devem priorizar a compatibilidade entre a versão anterior e a nova versão durante a implantação. Para retornar a aplicação a uma versão anterior, o processo de entrega deverá declarar e verificar se essa versão suporta o esquema e os dados presentes. O histórico do Flyway, isoladamente, não comprova essa compatibilidade.

Quando for necessária uma correção no banco, ela deverá ser preparada e versionada como uma nova migração e aplicada pelo mesmo fluxo administrativo. A recuperação de dados dependerá de uma estratégia de backup e restauração testada. A operação de consulta de recuperação informa as ações previstas; ela não executa o retorno da aplicação nem comprova, por si só, a compatibilidade.

## Consequências

### Positivas

- O esquema passa a ter alterações versionadas junto com o código e histórico consultável por ambiente.
- Uma migração criada em uma branch poderá ser aplicada após uma versão posterior já executada, desde que suas dependências sejam atendidas.
- O processo de entrega poderá inspecionar e controlar a aplicação das migrações antes de liberar o tráfego.

### Custos e cuidados

- Migrações fora de ordem podem produzir resultados diferentes em bancos com históricos distintos e exigem testes dos dois percursos.
- Os endpoints de administração e o mecanismo que impede o tráfego de negócio precisam funcionar com o esquema ainda não atualizado.
- O controle de autenticação e autorização das operações administrativas e a compatibilidade entre versões precisam ser implementados e testados.
- Scripts corretivos e restauração exigem planejamento, principalmente para alterações destrutivas ou de dados.

## Alternativas consideradas

- **Aplicação automática na inicialização:** adotada temporariamente por simplificar a inicialização; não oferece o acionamento explícito planejado para o processo de entrega.
- **Migrações manuais sem Flyway:** exigiriam um mecanismo próprio para histórico, validação e coordenação de execução.

## Pendências de implementação

- Implementar e testar o script de criação, as dependências e a configuração do Flyway para PostgreSQL.
- Definir os caminhos HTTP, formatos de resposta e mecanismo de autorização dos endpoints administrativos, preservando as operações descritas nesta ADR.
- Implementar o controle de disponibilidade para tráfego de negócio e o acesso administrativo independente do esquema pendente.
- Testar reconstrução do banco, execução fora de ordem, conflitos de versão, checksums, falhas e concorrência.
- Documentar e testar a declaração de compatibilidade entre versões, o rollout, o rollback da aplicação e os procedimentos de backup e restauração.
