# ADR-007 - Notificações do cliente por SSE

- **Data:** 21/12/2026
- **Status:** Aceita
- **Relacionada:** [ADR-002 - Adoção de arquitetura hexagonal](ADR-002-adocao-arquitetura-hexagonal.md), [ADR-006 - Autorização baseada em papéis e escopos](ADR-006-autorizacao-baseada-em-papeis-e-escopos.md), [RFC-001 - Arquitetura hexagonal](../rfc/RFC-001-arquitetura-hexagonal.md)

## Contexto

O cliente precisa acompanhar as mudanças de suas ordens de serviço e dos serviços incluídos nelas. Também precisa consultar o estado atual da OS e decidir o orçamento inicial e os Serviços da OS adicionais. As notificações devem alcançar somente o cliente associado às ordens.

## Decisão

Disponibilizar `GET /api/notificacoes` como um fluxo Server-Sent Events (SSE), autenticado por uma Conta com papel `CLIENTE`. O fluxo reúne eventos de todas as OS vinculadas ao Cliente da Conta autenticada.

Emitir um evento quando o status de uma OS mudar e quando um Serviço da OS for incluído, receber uma decisão orçamentária, iniciar ou concluir sua execução. A decisão sobre um Serviço da OS adicional gera seu evento mesmo que o status da OS não mude. O evento identifica a OS e, quando se refere a um serviço, também identifica esse serviço e o tipo de mudança ou sua nova situação. O motivo de encerramento deve acompanhar o evento de finalização para diferenciar conclusão dos serviços, rejeição do orçamento inicial e encerramento pelo atendente antes da decisão.

Disponibilizar eventos somente após a confirmação da operação que os gerou. A conexão recebe eventos novos enquanto estiver ativa; reconectar não recupera eventos anteriores. As consultas autenticadas de OS continuam disponíveis para obter o estado atual.

O fluxo deve obter o Cliente a partir da Conta autenticada e verificar a propriedade das OS. Não se deve autorizar a conexão ou filtrar dados usando apenas um identificador de Cliente informado pelo requisitante. As permissões da Conta `CLIENTE` incluem `notificacao:acompanhar`; a autorização da consulta própria usa `ordem:consultar-propria`.

## Consequências

### Positivas

- O cliente acompanha mudanças das OS e dos serviços sem precisar consultar repetidamente a API.
- O protocolo mantém o servidor como origem das notificações e usa a autenticação e autorização já definidas para a API.
- As consultas REST continuam sendo a referência para obter o estado atual após uma conexão ou reconexão.

### Custos e cuidados

- A aplicação precisa manter conexões SSE e direcionar cada evento ao Cliente autorizado.
- Eventos só são entregues a conexões ativas; a API de consulta deve permitir recuperar o estado atual.
- O adaptador só pode publicar uma mudança depois que sua transação for confirmada.

## Alternativas consideradas

- **Consultas periódicas pelo cliente:** descartadas para as notificações em tempo real, pois geram requisições repetidas mesmo sem mudanças.
- **WebSocket:** descartado porque o fluxo definido é de notificações do servidor para o cliente; as decisões do cliente continuam em operações HTTP autenticadas.
- **Replay de eventos após reconexão:** descartado nesta etapa. A consulta REST autenticada fornece o estado atual, e o fluxo SSE entrega somente eventos novos.
