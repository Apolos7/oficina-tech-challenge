# Requisitos Funcionais — Sistema de Gestão de Oficina Mecânica

## 1. Objetivo e fontes

Este documento define os requisitos funcionais do MVP do **Sistema Integrado de Atendimento e Execução de Serviços** de uma oficina mecânica.

O [modelo de domínio](ddd/modelo-de-dominio.md) detalha os agregados e regras; a [matriz de transições](matriz-transicoes-os.md) descreve o fluxo de status. As decisões pendentes estão centralizadas em [Pontos em aberto](pontos-abertos.md).

## 2. Atores

| Ator | Responsabilidades no sistema |
| --- | --- |
| Atendente | Identifica e cadastra clientes e veículos, abre e prioriza OS, registra recebimento e entrega. |
| Mecânico | Registra diagnóstico, inclui peças, insumos e serviços extras, executa e finaliza a OS. |
| Estoquista | Controla estoque, registra pendências, compra e recebimento de peças e insumos. |
| Cliente | Consulta a OS, avalia orçamentos, autoriza reparos adicionais e retira o veículo. |

## 3. Requisitos funcionais

### 3.1 Gestão de clientes

- **RF-01 — Identificar cliente por CPF/CNPJ:** o sistema deve permitir ao atendente localizar um cliente pelo CPF ou CNPJ antes da abertura de uma OS.
- **RF-02 — Validar CPF/CNPJ:** primeiro buscar o documento na base de clientes. Se não for encontrado, validar os dígitos verificadores pelo Módulo 11; permitir o cadastro somente se válido.
- **RF-03 — Manter clientes:** o sistema deve permitir cadastrar, consultar, atualizar e excluir clientes. A exclusão deve ser recusada quando o cliente participar de uma OS ou possuir outro vínculo que precise ser preservado; não há desativação do cadastro.
- **RF-04 — Tratar cliente não localizado:** quando não houver cliente para o CPF/CNPJ pesquisado, o sistema deve permitir seu cadastro; também deve permitir a atualização de um cadastro existente quando necessária.

No cadastro de clientes, e-mail é obrigatório e telefone é opcional. Quando informado, o telefone deve conter exatamente 11 dígitos, sem pontuação.

O formato de e-mail atualmente aceito é não citado e usa caracteres ASCII, com parte local de até 64 caracteres e domínio com pelo menos dois rótulos. A validação rejeita pontos consecutivos e não confirma a existência da caixa postal.

### 3.2 Gestão de veículos

- **RF-05 — Identificar veículo por placa:** o sistema deve permitir ao atendente localizar um veículo pela placa durante a abertura da OS.
- **RF-06 — Validar placa:** primeiro buscar a placa na base de veículos. Se não for encontrada, validar seu formato Mercosul `LLLNLNN` ou tradicional `LLLNNNN`; permitir o cadastro somente se válido.
- **RF-07 — Manter veículos:** o sistema deve permitir cadastrar, consultar, atualizar e excluir veículos por meio do cliente ao qual estão vinculados, registrando ao menos placa, marca, modelo e ano. A exclusão deve ser recusada quando o veículo participar de uma OS ou possuir outro vínculo que precise ser preservado; não há desativação do cadastro.
- **RF-08 — Tratar veículo não localizado:** quando a placa não for encontrada, o sistema deve permitir cadastrar o veículo; também deve permitir atualizar um cadastro existente quando necessário.

### 3.3 Gestão de catálogo e estoque

- **RF-09 — Manter serviços:** o sistema deve permitir cadastrar, consultar, atualizar e excluir serviços do catálogo, incluindo as informações necessárias para compor o orçamento. Alterações ou exclusões no catálogo não devem modificar serviços e orçamentos já registrados em uma OS.
- **RF-10 — Manter peças e insumos:** o sistema deve permitir cadastrar, consultar, atualizar e excluir peças e insumos, mantendo sua identificação, descrição, tipo e saldo disponível. A exclusão deve ser recusada quando houver vínculos a preservar, como reserva ou uso em uma OS; não há desativação desses itens.
- **RF-11 — Consultar disponibilidade:** o mecânico deve poder consultar a lista de peças e insumos disponíveis ao incluí-los em uma OS.
- **RF-12 — Reservar estoque na inclusão:** ao incluir uma peça ou insumo em um serviço da OS, o sistema deve reservar imediatamente toda a quantidade necessária quando houver saldo suficiente. Se o saldo não cobrir a quantidade total, não deve haver reserva parcial nem redução do saldo.
- **RF-13 — Registrar pendência de estoque:** quando não houver saldo para toda a quantidade necessária na inclusão, o sistema deve registrar o Item do Serviço inteiro como pendente na OS e manter a pendência associada ao Item de Estoque, referenciada pelo UUID do Item do Serviço.
- **RF-14 — Gerar pedido de compra:** após a aprovação do orçamento, o estoquista deve poder consultar as pendências de cada Item de Estoque e gerar um Pedido de Compra para cada Item do Serviço pendente de uma OS aprovada. O pedido representa a compra efetiva e atende integralmente à quantidade necessária daquele item; não passa por aprovação própria nem tem recebimento parcial.
- **RF-15 — Registrar recebimento integral:** o estoquista deve poder registrar o recebimento integral de um Pedido de Compra. Na mesma transação, o sistema deve atualizar o saldo do Item de Estoque e reservar a quantidade para o Item do Serviço que originou o pedido.
- **RF-16 — Registrar itens utilizados:** ao registrar o uso de peças e insumos reservados, o sistema deve registrar o consumo sem descontar novamente o saldo disponível, já reduzido na reserva.
- **RF-48 — Consultar uso de item de estoque:** o sistema deve permitir identificar as OS e os itens de serviço associados a uma peça ou insumo.

### 3.4 Criação e recebimento da ordem de serviço

- **RF-17 — Criar OS:** o atendente deve poder criar uma ordem de serviço associando exatamente um cliente identificado e um veículo vinculado a esse cliente.
- **RF-18 — Registrar serviços solicitados:** a OS deve permitir a inclusão dos serviços solicitados pelo cliente, como troca de óleo e alinhamento.
- **RF-19 — Incluir peças e insumos na OS:** a OS deve permitir incluir, em cada serviço, os itens de estoque necessários e suas quantidades. Cada Item do Serviço possui UUID próprio e mantém o vínculo com o Item de Estoque e o preço aplicado no orçamento. Na inclusão, fica reservado se houver saldo para toda a quantidade ou pendente se não houver; não há reserva parcial.
- **RF-20 — Gerar número da OS:** ao registrar o recebimento da OS, o sistema deve gerar seu identificador único em formato UUID.
- **RF-21 — Registrar OS recebida:** o atendente deve poder registrar a OS como recebida. O sistema deve atribuir o status **Recebida**.
- **RF-22 — Notificar criação/recebimento:** após a OS ser recebida e numerada, o sistema deve disponibilizar ou enviar ao cliente uma notificação contendo o número da OS.
- **RF-23 — Incluir solicitação adicional inicial:** antes do diagnóstico, o cliente deve poder solicitar a inclusão de novos serviços na OS, sujeitos às regras de orçamento e aprovação aplicáveis.
- **RF-47 — Corrigir item incluído indevidamente:** o sistema deve permitir ao usuário cancelar um Item do Serviço reservado ou pendente enquanto a OS ainda não entrou em **Aguardando aprovação**. O cancelamento mantém o item na OS para rastreio; se estava reservado, devolve a quantidade ao saldo livre; se estava pendente, remove a referência da pendência no Item de Estoque. Depois de a OS entrar em Aguardando aprovação, o usuário não pode incluir, alterar nem cancelar individualmente os itens do orçamento. A rejeição do orçamento continua cancelando os itens ativos como parte do encerramento da OS. Como Pedidos de Compra só são gerados após a aprovação, não há pedido a cancelar nesse fluxo de correção.

### 3.5 Diagnóstico, orçamento e aprovação

- **RF-24 — Registrar diagnóstico:** o mecânico deve poder registrar o início do diagnóstico de uma OS; o sistema deve atribuir o status **Em diagnóstico**.
- **RF-25 — Notificar diagnóstico:** ao entrar em diagnóstico, o sistema deve disponibilizar ou enviar ao cliente uma notificação com a situação e o número da OS.
- **RF-26 — Gerar orçamento automático:** o sistema deve gerar o orçamento da OS a partir dos serviços, peças e insumos incluídos, registrando os valores aplicados para preservação comercial e histórica.
- **RF-27 — Aguardar aprovação:** após a geração do orçamento, o sistema deve registrar a OS como **Aguardando aprovação** e disponibilizar ou enviar o orçamento ao cliente. A composição comercial do orçamento fica congelada: o usuário não pode incluir, alterar nem cancelar individualmente seus itens durante a avaliação ou após a aprovação. A rejeição do orçamento cancela os itens ativos como parte do encerramento da OS; o recebimento de um Pedido de Compra aprovado ainda pode mudar um item de pendente para reservado.
- **RF-28 — Registrar decisão do orçamento:** o cliente deve poder aprovar ou rejeitar o orçamento. O sistema deve registrar a decisão; em caso de rejeição, finalizar a OS e cancelar seus itens reservados ou pendentes, preservando-os para rastreio. As quantidades reservadas voltam ao saldo livre. Nenhum Pedido de Compra existe para a OS rejeitada, pois a geração só é permitida após a aprovação do orçamento.
- **RF-29 — Impedir execução sem aprovação:** uma OS somente poderá iniciar execução quando houver orçamento aprovado. A existência de itens pendentes não impede o início da OS.

### 3.6 Priorização e execução dos serviços

- **RF-30 — Priorizar OS aprovada:** o atendente deve poder priorizar ordens de serviço com orçamento aprovado, consultando a lista de OS aprovadas e os critérios de priorização definidos pela oficina.
- **RF-31 — Iniciar execução:** o sistema deve permitir iniciar a execução de uma OS aprovada e atribuir o status **Em execução**.
- **RF-32 — Registrar execução:** o mecânico deve poder registrar a execução dos serviços autorizados na OS. Um Serviço da OS não pode ser executado enquanto houver Item do Serviço pendente entre seus componentes; os demais serviços da OS podem prosseguir.
- **RF-33 — Propor reparos adicionais:** o mecânico deve poder registrar na OS uma necessidade de reparo adicional vinculada a um Serviço do catálogo, com descrição, valor proposto e decisão inicialmente pendente. O valor proposto pertence ao reparo e não compõe nem altera o orçamento original da OS.
- **RF-34 — Registrar decisão sobre reparos adicionais:** o sistema deve registrar a autorização ou recusa do cliente para cada reparo adicional. Reparos pendentes ou recusados não podem ser executados nem cobrados. Os efeitos da decisão sobre o status da OS e as peças necessárias permanecem em aberto.

### 3.7 Finalização, entrega e acompanhamento

- **RF-35 — Finalizar OS:** o mecânico deve poder registrar a conclusão dos serviços. O sistema deve atribuir o status **Finalizada**.
- **RF-36 — Notificar finalização:** após a finalização, o sistema deve disponibilizar ou enviar ao cliente uma notificação que diferencie serviços concluídos de encerramento por rejeição do orçamento.
- **RF-37 — Registrar entrega:** o atendente deve poder registrar a OS como entregue, atribuindo o status **Entregue**.
- **RF-38 — Validar retirada:** a retirada do veículo pelo cliente deve requerer a identificação do cliente e o número da OS.
- **RF-39 — Notificar entrega:** após o registro de entrega, o sistema deve disponibilizar ou enviar ao cliente uma notificação da nova situação.
- **RF-40 — Consultar andamento pelo cliente:** o cliente deve poder consultar, por API, o andamento e os dados relevantes de sua OS.
- **RF-41 — Listar e detalhar OS:** usuários administrativos devem poder listar as ordens de serviço e consultar seus detalhes, incluindo cliente, veículo, serviços, peças e insumos, orçamento e pendências. Atendimentos anteriores devem ser recuperáveis como histórico do cliente e do veículo. O histórico é consultado a partir dos dados transacionais armazenados e dos logs da aplicação.

### 3.8 Status e transições da OS

- **RF-42 — Manter status previstos:** a OS deve possuir os status **Recebida**, **Em diagnóstico**, **Aguardando aprovação**, **Em execução**, **Finalizada** e **Entregue**.
- **RF-43 — Controlar transições de status:** o sistema deve alterar o status a partir das ações autorizadas e impedir transições incompatíveis com o fluxo de negócio.
- **RF-44 — Aplicar fluxo principal de status:** a sequência principal deve ser: `Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue`.
- **RF-45 — Consultar histórico:** o histórico da OS deve ser consultado a partir dos dados transacionais armazenados e dos logs da aplicação. Os detalhes dos fatos disponíveis e da consulta ainda devem ser definidos.

### 3.9 Indicadores operacionais

- **RF-46 — Monitorar tempo médio de execução:** o sistema deve calcular ou disponibilizar o monitoramento do tempo médio de execução dos serviços, utilizando as informações de início e conclusão registradas nas OS.

## 4. Regras de negócio consolidadas

- **RN-01:** buscar o CPF/CNPJ na base antes de validar; se não for encontrado, validar pelo Módulo 11 e impedir o cadastro quando inválido.
- **RN-02:** buscar a placa na base antes de validar; se não for encontrada, validar o formato e impedir o cadastro quando inválido.
- **RN-03:** um cliente pode ter vários veículos; cada veículo pertence a um único cliente. Cada OS deve estar vinculada a exatamente um cliente e um veículo pertencente a esse cliente.
- **RN-04:** o recebimento aciona a geração do identificador único da OS em formato UUID.
- **RN-05:** peças e insumos são reservados integralmente quando incluídos na OS, se houver saldo para toda a quantidade; caso contrário, o Item do Serviço inteiro fica pendente, sem reserva parcial. Uma quantidade reservada deixa de estar disponível para outras OS.
- **RN-06:** o orçamento deve refletir os serviços, peças e insumos registrados na OS no momento de sua geração.
- **RN-07:** iniciar a execução depende de orçamento aprovado; uma OS pode conter itens pendentes, mas serviços que dependam deles não podem ser executados. A rejeição finaliza a OS, cancela os itens reservados ou pendentes e devolve ao saldo as quantidades reservadas.
- **RN-08:** reparos adicionais referenciam um Serviço do catálogo e mantêm valor proposto próprio, separado do orçamento original da OS. Reparos pendentes ou recusados não podem ser executados nem cobrados; os efeitos da decisão sobre o status da OS e as peças necessárias ainda precisam ser definidos.
- **RN-09:** o consumo efetivo é registrado sem novo desconto no saldo disponível, já reduzido na reserva.
- **RN-10:** a entrega do veículo somente pode ser registrada após a finalização da OS e mediante identificação do cliente e número da OS.
- **RN-11:** o cadastro deve verificar duplicidade de CPF/CNPJ e placa nos dados existentes.
- **RN-12:** na inclusão, o Item do Serviço fica `RESERVADO` se houver saldo para sua quantidade total ou `PENDENTE` se não houver; após o recebimento integral do Pedido de Compra, `PENDENTE → RESERVADO`; durante execução, `RESERVADO → UTILIZADO`. Antes de a OS entrar em **Aguardando aprovação**, um item reservado ou pendente pode passar a `CANCELADO`; a reserva volta ao saldo livre ou a pendência é removida. A partir de Aguardando aprovação, a composição do orçamento fica congelada. Na rejeição, os itens ainda reservados ou pendentes passam a `CANCELADO`, permanecendo na OS.

## 5. Pendências para validação

- Detalhar os fatos disponíveis no histórico e sua consulta a partir dos dados transacionais e logs.
- Confirmar se a priorização é obrigatória antes da execução de toda OS aprovada.
- Definir os efeitos da autorização ou recusa de reparos adicionais sobre os status da OS e as peças necessárias, bem como a relação de **em análise** com os seis status.
- Identificar os demais vínculos que impedem a exclusão de clientes, veículos e itens de estoque.

Os detalhes e documentos relacionados estão em [Pontos em aberto](pontos-abertos.md).

## 6. Critérios de aceite do fluxo principal

O fluxo principal estará atendido quando for possível demonstrar, por API, que:

1. Um atendente localiza ou cadastra cliente e veículo válidos e cria uma OS com serviços solicitados.
2. Peças e insumos são reservados integralmente no momento da inclusão quando há saldo suficiente; se faltar qualquer quantidade, o Item do Serviço inteiro fica pendente, sem redução do saldo. Antes de Aguardando aprovação, o cancelamento devolve reservas ou remove pendências. Após a aprovação do orçamento, o estoquista pode gerar Pedidos de Compra integrais; seu recebimento reserva a quantidade para o Item do Serviço de origem. O consumo não desconta o saldo novamente.
3. O sistema gera o orçamento, o disponibiliza ao cliente e registra sua aprovação ou rejeição.
4. Uma OS aprovada percorre os status previstos até ser finalizada e entregue, sem permitir início da execução antes da aprovação. A OS pode iniciar execução com pendências, mas serviços que dependam dos itens pendentes permanecem bloqueados.
5. O cliente consulta o progresso da sua OS por API.
6. A administração lista e detalha OS, recupera atendimentos anteriores por cliente e veículo, mantém os cadastros e consulta o indicador de tempo médio de execução.
7. Um reparo adicional pendente ou recusado não pode ser executado nem cobrado; a autorização e a recusa ficam registradas.
8. A rejeição do orçamento finaliza a OS e cancela seus itens reservados ou pendentes, que permanecem registrados; reservas voltam ao saldo livre. Nenhum Pedido de Compra existe para uma OS rejeitada, pois só pode ser gerado depois da aprovação do orçamento. Alterações no catálogo não modificam serviços e orçamentos já registrados.
