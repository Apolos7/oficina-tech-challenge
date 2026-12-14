# Implementação de auditoria com Envers

## Cobertura atual

Clientes, veículos e serviços são entidades de persistência na infraestrutura e usam Hibernate Envers. Os adaptadores de clientes, veículos e serviços gravam e atualizam dados por JPA; as consultas continuam sem dependência de ORM no domínio. Operações em lote ou SQL direto não passam pelos eventos de entidade e não devem ser usadas em caminhos de negócio auditados.

Cada revisão usa `REVINFO` e as tabelas versionadas `cliente_AUD`, `veiculo_AUD` e `servico_AUD`, criadas por migrations Flyway. Inclusões, alterações e exclusões são gravadas na mesma transação da alteração de negócio. A migration `REVINFO` aceita autor nulo para tarefas técnicas, inicialização, testes legados ou fluxos executados antes da integração da autenticação.

## Identidade de revisão

O listener de revisão obtém a identidade exclusivamente do principal autenticado no `SecurityContext`. O principal precisa implementar `IdentificadorUsuarioAutenticado` e retornar o ID estável da conta. Username, cabeçalhos ou campos recebidos do cliente não são usados como identidade. Sem autenticação ou sem esse contrato, `ACTOR_ID` permanece nulo; as chamadas de negócio devem passar a fornecer o principal confiável quando a autenticação for integrada.

## Consulta, autorização e dados

A porta de consulta exige a autoridade `AUDITORIA_CONSULTAR`; ausência de autenticação, identidade anônima ou autoridade resulta em acesso negado. O projeto ainda não possui autenticação HTTP/JWT nem controladores REST, portanto a proteção está na fronteira do caso de uso e deve ser conectada ao mecanismo JWT quando ele for incorporado.

A resposta inclui ID do registro, revisão, instante, tipo de operação, autor e nomes dos campos alterados. Valores dos campos de cliente (`nome`, documento, e-mail e telefone) são redigidos; os valores de outros registros são incluídos para a autoridade dedicada. A aplicação não expõe consulta em lote nem exclusão de revisões.

Não existe política de expurgo aprovada. Até que uma regra de retenção seja definida, as revisões são preservadas sem expurgo automático. A remoção manual ou automática de dados de auditoria não faz parte desta entrega.

## Limite de ordens de serviço

A ordem de serviço, o estoque e os pedidos ainda não têm adaptadores de persistência integrados; a persistência está na issue [#73](https://github.com/Apolos7/oficina-tech-challenge/issues/73). Por isso, esta etapa não cria um esquema paralelo para a OS. A consulta tipa a OS como não disponível até sua persistência e suas entidades auditadas serem entregues; a integração final das escritas e da consulta histórica deve ocorrer junto à #73.
