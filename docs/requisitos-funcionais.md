# Requisitos Funcionais — Sistema de Gestão de Oficina Mecânica

## 1. Objetivo e fontes

Este documento define os requisitos funcionais do MVP do **Sistema Integrado de Atendimento e Execução de Serviços** de uma oficina mecânica.

O [modelo de domínio](ddd/modelo-de-dominio.md) detalha os agregados e regras; a [matriz de transições](matriz-transicoes-os.md) descreve o fluxo de status. A autorização está definida na [ADR-006](adr/ADR-006-autorizacao-baseada-em-papeis-e-escopos.md), e as notificações SSE na [ADR-007](adr/ADR-007-notificacoes-cliente-sse.md). As decisões pendentes estão centralizadas em [Pontos em aberto](pontos-abertos.md).

## 2. Atores

| Ator | Responsabilidades no sistema |
| --- | --- |
| Atendente | Identifica e cadastra clientes e veículos, abre e prioriza OS, registra recebimento e entrega. |
| Mecânico | Registra diagnóstico, inclui peças, insumos e serviços extras, executa e finaliza a OS. |
| Estoquista | Controla estoque, registra pendências, compra e recebimento de peças e insumos. |
| Cliente | Autentica-se com sua conta, consulta as próprias OS, avalia orçamentos, autoriza reparos adicionais, acompanha notificações e retira o veículo. |

## 3. Requisitos funcionais

### 3.1 Gestão de clientes

- **RF-01 — Identificar cliente por CPF/CNPJ:** o sistema deve permitir ao atendente localizar um cliente pelo CPF ou CNPJ antes da abertura de uma OS.
- **RF-02 — Validar CPF/CNPJ:** primeiro buscar o documento na base de clientes. Se não for encontrado, validar os dígitos verificadores pelo Módulo 11; permitir o cadastro somente se válido.
- **RF-03 — Manter clientes:** o sistema deve permitir cadastrar, consultar, atualizar e excluir clientes. A exclusão deve ser recusada quando o cliente participar de uma OS ou possuir outro vínculo que precise ser preservado; não há desativação do cadastro.
- **RF-04 — Tratar cliente não localizado:** quando não houver cliente para o CPF/CNPJ pesquisado, o sistema deve permitir seu cadastro; também deve permitir a atualização de um cadastro existente quando necessária.

No cadastro de clientes, e-mail é obrigatório e telefone é opcional. Quando informado, o telefone deve conter exatamente 11 dígitos, sem pontuação.

Um cliente que possua veículos não pode ser excluído, mesmo que eles não participem de uma OS; os veículos devem ser excluídos separadamente. Não há exclusão em cascata.

O formato de e-mail atualmente aceito é não citado e usa caracteres ASCII, com parte local de até 64 caracteres e domínio com pelo menos dois rótulos. A validação rejeita pontos consecutivos e não confirma a existência da caixa postal.

### 3.2 Gestão de veículos

- **RF-05 — Identificar veículo por placa:** o sistema deve permitir ao atendente localizar um veículo pela placa durante a abertura da OS.
- **RF-06 — Validar placa:** primeiro buscar a placa na base de veículos. Se não for encontrada, validar seu formato Mercosul `LLLNLNN` ou tradicional `LLLNNNN`; permitir o cadastro somente se válido.
- **RF-07 — Manter veículos:** o sistema deve permitir cadastrar, consultar, atualizar e excluir veículos por meio do cliente ao qual estão vinculados, registrando ao menos placa, marca, modelo e ano. A exclusão deve ser recusada quando o veículo participar de uma OS ou possuir outro vínculo que precise ser preservado; não há desativação do cadastro.
- **RF-08 — Tratar veículo não localizado:** quando a placa não for encontrada, o sistema deve permitir cadastrar o veículo; também deve permitir atualizar um cadastro existente quando necessário.

### 3.3 Gestão de catálogo e estoque

- **RF-09 — Manter serviços:** o sistema deve permitir cadastrar, consultar, atualizar e excluir serviços do catálogo, incluindo as informações necessárias para compor o orçamento. Alterações ou exclusões no catálogo não devem modificar serviços e orçamentos já registrados em uma OS.

Cada serviço é identificado por UUID. Não há regra de unicidade para descrição ou preço; descrições repetidas podem coexistir no catálogo.
- **RF-10 — Manter peças e insumos:** o sistema deve permitir cadastrar, consultar, atualizar e excluir peças e insumos, mantendo sua identificação, descrição, tipo e saldo disponível. A exclusão deve ser recusada quando houver vínculos a preservar, como reserva ou uso em uma OS; não há desativação desses itens.
- **RF-11 — Consultar disponibilidade:** o mecânico deve poder consultar a lista de peças e insumos disponíveis ao incluí-los em uma OS.
- **RF-12 — Reservar estoque na inclusão:** ao incluir uma peça ou insumo em um serviço da OS, o sistema deve reservar imediatamente toda a quantidade necessária quando houver saldo suficiente. Se o saldo não cobrir a quantidade total, não deve haver reserva parcial nem redução do saldo.
- **RF-13 — Registrar pendência de estoque:** quando não houver saldo para toda a quantidade necessária na inclusão, o sistema deve registrar o Item do Serviço inteiro como pendente na OS e manter a pendência associada ao Item de Estoque, referenciada pelo UUID do Item do Serviço.
- **RF-14 — Gerar pedido de compra:** o estoquista deve poder consultar as pendências de cada Item de Estoque e gerar um Pedido de Compra para cada Item do Serviço pendente cujo `ServicoDaOS` de origem esteja `APROVADO`. A aprovação de outro serviço ou de uma rodada anterior não autoriza a compra para um serviço ainda pendente. O pedido representa a compra efetiva e atende integralmente à quantidade necessária daquele item; não passa por aprovação própria nem tem recebimento parcial.
- **RF-15 — Registrar recebimento integral:** o estoquista deve poder registrar o recebimento integral de um Pedido de Compra. Na mesma transação, o sistema deve atualizar o saldo do Item de Estoque e reservar a quantidade para o Item do Serviço que originou o pedido.
- **RF-16 — Registrar itens utilizados:** ao registrar o uso de peças e insumos reservados, o sistema deve registrar o consumo sem descontar novamente o saldo disponível, já reduzido na reserva.
- **RF-48 — Consultar uso de item de estoque:** o sistema deve permitir identificar as OS e os itens de serviço associados a uma peça ou insumo.

### 3.4 Criação e recebimento da ordem de serviço

- **RF-17 — Criar OS:** o atendente deve poder criar uma ordem de serviço associando exatamente um cliente identificado e um veículo vinculado a esse cliente.
- **RF-18 — Registrar serviços solicitados:** a OS deve permitir a inclusão dos serviços solicitados pelo cliente, como troca de óleo e alinhamento.
- **RF-19 — Incluir peças e insumos na OS:** a OS deve permitir incluir, em cada serviço, os itens de estoque necessários e suas quantidades. Cada Item do Serviço possui UUID próprio e mantém o vínculo com o Item de Estoque e o preço aplicado no orçamento. Na inclusão, fica reservado se houver saldo para toda a quantidade ou pendente se não houver; não há reserva parcial.
- **RF-20 — Gerar número da OS:** ao registrar o recebimento da OS, o sistema deve gerar seu identificador único em formato UUID.
- **RF-21 — Registrar OS recebida:** o atendente deve poder registrar a OS como recebida. O sistema deve atribuir o status **Recebida**.
- **RF-22 — Notificar criação/recebimento:** após a OS ser recebida e numerada, o sistema deve emitir no fluxo de notificações do cliente um evento contendo o número da OS.
- **RF-23 — Registrar serviços solicitados no recebimento:** enquanto a OS está **Recebida**, o atendente deve registrar os serviços inicialmente solicitados pelo cliente. Eles formam o escopo de entrada e não são reparos adicionais.
- **RF-47 — Corrigir item incluído indevidamente:** durante o diagnóstico, antes de enviar o orçamento da rodada atual, o usuário pode cancelar um Item do Serviço `RESERVADO` ou `PENDENTE` que pertence a um serviço ainda não aprovado. O cancelamento mantém o item na OS para rastreio; se estava reservado, devolve a quantidade ao saldo livre; se estava pendente, remove a referência da pendência no Item de Estoque. Enquanto o orçamento enviado aguarda decisão, sua composição fica congelada. Após aprovação, serviços e itens aprovados não podem ser alterados; uma nova necessidade exige que o mecânico inicie outro diagnóstico e inclua um Serviço da OS adicional. A recusa desse adicional cancela seus itens como consequência da decisão do cliente.

### 3.5 Diagnóstico, orçamento e aprovação

- **RF-24 — Registrar diagnóstico:** o mecânico deve poder registrar o início do diagnóstico de uma OS que tenha ao menos um Serviço da OS; o sistema deve atribuir o status **Em diagnóstico**.
- **RF-25 — Notificar diagnóstico:** ao entrar em diagnóstico, o sistema deve emitir no fluxo de notificações do cliente um evento com a situação e o número da OS.
- **RF-26 — Gerar orçamento automático:** o sistema deve gerar o orçamento da OS a partir dos serviços, peças e insumos incluídos, registrando os valores aplicados para preservação comercial e histórica.
- **RF-27 — Aguardar aprovação:** após gerar e enviar um orçamento de uma OS que tenha ao menos um Serviço da OS, o sistema deve registrar a OS como **Aguardando aprovação**. A composição enviada fica congelada durante a decisão. O cliente registra explicitamente a aprovação ou rejeição do orçamento inicial. A aprovação atualiza o orçamento e marca como aprovados os Serviços da OS ativos enviados, mas não altera por si só o status da OS, que permanece **Aguardando aprovação** até o mecânico iniciar a execução. Antes de o cliente registrar essa primeira decisão, o atendente pode finalizar a OS; após a decisão, essa ação não se aplica. Depois de uma aprovação, serviços e itens aprovados permanecem imutáveis. Se o mecânico identificar outra necessidade durante a execução, pode iniciar novo diagnóstico e incluir Serviços da OS adicionais; antes de enviar esse orçamento atualizado, pode corrigir itens dos serviços adicionais ainda não aprovados. Ao enviar, a OS volta a **Aguardando aprovação** e a nova composição fica congelada. Serviços já aprovados permanecem aprovados; os novos adicionais começam pendentes.
- **RF-28 — Registrar decisões do orçamento:** o sistema deve registrar a ação explícita do cliente de aprovar ou rejeitar o orçamento inicial; a rejeição finaliza a OS e cancela os serviços e itens ainda ativos, devolvendo reservas ao saldo livre e removendo pendências. Em ciclos posteriores, o cliente decide cada Serviço da OS adicional: aprovar inclui seu valor no total aprovado e permite sua execução; recusar marca o serviço como `RECUSADO`, cancela somente esse serviço e seus itens e retorna a OS à execução após todas as decisões da rodada. A decisão sobre cada serviço deve gerar um evento de notificação desse serviço, mesmo quando o status da OS não mudar. A recusa de um adicional não rejeita o orçamento inicial nem finaliza a OS.
- **RF-29 — Impedir execução sem aprovação:** uma OS somente poderá iniciar execução quando houver orçamento aprovado. A existência de itens pendentes não impede o início da OS.

### 3.6 Priorização e execução dos serviços

- **RF-30 — Priorizar OS aprovada:** o sistema deve permitir que o atendente ordene manualmente e de forma opcional as OS aprovadas para execução, conforme decisões externas ao sistema. O sistema não calcula critérios nem pontuações de prioridade, e a ausência de priorização não impede o início da execução.
- **RF-31 — Iniciar execução:** o sistema deve permitir iniciar a execução de uma OS aprovada e atribuir o status **Em execução**.
- **RF-32 — Registrar execução:** o mecânico deve poder registrar o início e a conclusão dos serviços autorizados na OS. Um Serviço da OS não pode ser executado enquanto houver Item do Serviço pendente entre seus componentes; os demais serviços da OS podem prosseguir. O início e a conclusão de cada serviço devem gerar eventos de notificação ao cliente.
- **RF-33 — Registrar reparos adicionais:** durante o diagnóstico, depois que os serviços solicitados pelo cliente já foram registrados na OS recebida, o mecânico deve poder incluir cada necessidade descoberta como um `ServicoDaOS` adicional, vinculado a um Serviço do catálogo, com descrição e preço aplicado próprios. O serviço adicional começa com situação orçamentária `PENDENTE` e pode conter Itens do Serviço. Sua inclusão deve gerar um evento de notificação ao cliente.
- **RF-34 — Registrar decisão sobre reparos adicionais:** após enviar o orçamento atualizado, o sistema deve registrar a decisão do cliente para cada `ServicoDaOS` adicional pendente. A aprovação altera sua situação para `APROVADO` e inclui seu valor no total aprovado; a recusa altera para `RECUSADO`, cancela o serviço e seus itens de estoque e não finaliza a OS. Serviços pendentes ou recusados não podem ser executados nem integrar o valor aprovado. Cada decisão deve gerar um evento de notificação do serviço, mesmo que o status da OS não mude.

### 3.7 Finalização, entrega e acompanhamento

- **RF-35 — Finalizar OS:** enquanto o orçamento inicial estiver aguardando uma ação explícita do cliente e nenhuma decisão tiver sido registrada, o atendente pode finalizar a OS. Assim que o cliente aprova ou rejeita o orçamento, essa ação não está disponível, ainda que o status da OS permaneça **Aguardando aprovação** após a aprovação. O mecânico pode finalizar uma OS em execução somente depois que todos os Serviços da OS aprovados forem concluídos; um serviço que dependa de Item do Serviço pendente deve aguardar seu recebimento e reserva. O sistema deve atribuir o status **Finalizada** e preservar a forma de encerramento.
- **RF-36 — Notificar finalização:** após a finalização, o sistema deve emitir no fluxo de notificações do cliente um evento que diferencie a conclusão dos serviços, a rejeição do orçamento inicial e o encerramento pelo atendente antes da decisão do orçamento.
- **RF-37 — Registrar entrega:** o atendente deve poder registrar a OS como entregue, atribuindo o status **Entregue**.
- **RF-38 — Validar retirada:** a retirada do veículo pelo cliente deve requerer a identificação do cliente e o número da OS.
- **RF-39 — Notificar entrega:** após o registro de entrega, o sistema deve emitir no fluxo de notificações do cliente um evento com a nova situação.
- **RF-40 — Consultar andamento pelo cliente:** o cliente autenticado deve poder consultar, por API, o andamento, orçamento e serviços de suas OS. A autorização deve derivar da Conta vinculada ao Cliente autenticado e impedir o acesso às OS de outro cliente.
- **RF-41 — Listar e detalhar OS:** usuários administrativos devem poder listar as ordens de serviço e consultar seus detalhes, incluindo cliente, veículo, serviços, peças e insumos, orçamento e pendências. Atendimentos anteriores devem ser recuperáveis como histórico do cliente e do veículo. O histórico considera os dados transacionais, os registros de auditoria e os logs da aplicação, com estratégia de auditoria ainda a definir.

### 3.8 Status e transições da OS

- **RF-42 — Manter status previstos:** a OS deve possuir os status **Recebida**, **Em diagnóstico**, **Aguardando aprovação**, **Em execução**, **Finalizada** e **Entregue**.
- **RF-43 — Controlar transições de status:** o sistema deve alterar o status a partir das ações autorizadas e impedir transições incompatíveis com o fluxo de negócio. A OS deve conter ao menos um Serviço da OS para avançar de **Recebida** para **Em diagnóstico** e para enviar orçamento. O atendente pode finalizar a OS antes da primeira decisão do cliente sobre o orçamento inicial; após essa decisão, essa ação fica indisponível. A rejeição inicial finaliza a OS por decisão do cliente; durante a execução, o mecânico pode finalizá-la depois de concluir todos os Serviços da OS aprovados.
- **RF-44 — Aplicar fluxo principal e ciclo adicional de status:** a sequência principal deve ser `Recebida → Em diagnóstico → Aguardando aprovação → Em execução → Finalizada → Entregue`. Antes da primeira decisão do cliente sobre o orçamento inicial, o atendente pode encerrar a OS em **Aguardando aprovação**. Durante a execução, o mecânico pode iniciar novo diagnóstico; após registrar serviços adicionais e enviar orçamento atualizado, a OS passa a **Aguardando aprovação**. Decididos todos os serviços adicionais da rodada, a OS retorna a **Em execução**; a recusa de um adicional não finaliza a OS. A finalização pelo mecânico exige a conclusão de todos os serviços aprovados, aguardando o recebimento e a reserva de qualquer item pendente necessário a esses serviços.
- **RF-45 — Consultar histórico:** o histórico da OS deve considerar os dados transacionais armazenados, os registros de auditoria e os logs da aplicação, com estratégia de auditoria ainda a definir. Os fatos de negócio disponíveis, a apresentação e a forma de consulta ainda devem ser definidos.

### 3.9 Indicadores operacionais

- **RF-46 — Monitorar tempo médio de execução:** o sistema deve calcular ou disponibilizar o monitoramento do tempo médio de execução dos serviços, utilizando as informações de início e conclusão registradas nas OS.

### 3.10 Conta, acesso e notificações do cliente

- **RF-49 — Criar conta de acesso do cliente:** ao cadastrar um cliente pela operação do atendente, o sistema deve receber `nomeUsuario` e `senhaInicial`, criar uma Conta com o papel `CLIENTE` e vinculá-la ao cliente cadastrado. O login utiliza o mesmo padrão de autenticação das demais contas.
- **RF-50 — Trocar senha inicial:** toda Conta, independentemente do fluxo de criação, deve exigir a troca da senha inicial no primeiro acesso. A autenticação deve sinalizar que a troca é obrigatória. Até a troca, a única operação autorizada deve ser a alteração da própria senha.
- **RF-51 — Autorizar operações do cliente:** a Conta com papel `CLIENTE` deve permitir consultar as OS vinculadas ao seu Cliente, decidir o orçamento inicial e decidir cada Serviço da OS adicional. O vínculo do cliente autenticado deve ser obtido da Conta; identificadores informados na requisição não substituem a verificação de propriedade.
- **RF-52 — Acompanhar mudanças por SSE:** o sistema deve disponibilizar `GET /api/notificacoes` como fluxo SSE autenticado para o cliente. O fluxo deve emitir eventos para todas as OS desse cliente sempre que houver mudança de status da OS, inclusão de Serviço da OS, decisão sobre o serviço ou início e conclusão de sua execução. Cada evento deve identificar a OS e, quando se referir a um Serviço da OS, também o serviço e o tipo de mudança ou nova situação. O fluxo entrega somente eventos novos enquanto a conexão está ativa, sem replay após reconexão; as APIs de consulta continuam sendo a fonte do estado atual.

## 4. Regras de negócio consolidadas

- **RN-01:** buscar o CPF/CNPJ na base antes de validar; se não for encontrado, validar pelo Módulo 11 e impedir o cadastro quando inválido.
- **RN-02:** buscar a placa na base antes de validar; se não for encontrada, validar o formato e impedir o cadastro quando inválido.
- **RN-03:** um cliente pode ter vários veículos; cada veículo pertence a um único cliente. Cada OS deve estar vinculada a exatamente um cliente e um veículo pertencente a esse cliente.
- **RN-04:** o recebimento aciona a geração do identificador único da OS em formato UUID.
- **RN-05:** peças e insumos são reservados integralmente quando incluídos na OS, se houver saldo para toda a quantidade; caso contrário, o Item do Serviço inteiro fica pendente, sem reserva parcial. Uma quantidade reservada deixa de estar disponível para outras OS.
- **RN-06:** o orçamento deve refletir os serviços, peças e insumos registrados na OS no momento de sua geração.
- **RN-07:** iniciar a execução depende de orçamento aprovado; uma OS pode conter itens pendentes, mas serviços que dependam deles não podem ser executados. Antes da primeira decisão do cliente sobre o orçamento inicial, o atendente pode finalizar a OS, cancelando os itens ativos, devolvendo ao saldo as quantidades reservadas e removendo as pendências. Após uma decisão do cliente, essa ação não se aplica. A rejeição do orçamento inicial também finaliza a OS e cancela seus itens ativos. O mecânico só pode finalizar uma OS em execução após a conclusão de todos os serviços aprovados; se algum deles depender de item pendente, deve aguardar o recebimento integral e a reserva.
- **RN-08:** um reparo adicional é um `ServicoDaOS` com indicador de adicional, criado durante o diagnóstico após o registro dos serviços solicitados pelo cliente. Cada serviço da OS possui situação orçamentária `PENDENTE`, `APROVADO` ou `RECUSADO`. O valor aprovado é calculado pela soma do valor total dos Serviços da OS ativos em `APROVADO`, incluindo seus itens; o valor pendente, pela soma do valor total dos Serviços da OS ativos em `PENDENTE`; `RECUSADO` é excluído. Aprovar o orçamento inicial aprova todos os serviços ativos nele incluídos. Nas rodadas posteriores, a decisão de cada adicional é individual. A recusa cancela somente o adicional e seus itens, libera reservas ou remove pendências e devolve a OS à execução. Pedido de Compra para item pendente só pode ser gerado se o `ServicoDaOS` correspondente estiver aprovado. Pagamento permanece fora do escopo.
- **RN-09:** o consumo efetivo é registrado sem novo desconto no saldo disponível, já reduzido na reserva.
- **RN-10:** a entrega do veículo somente pode ser registrada após a finalização da OS e mediante identificação do cliente e número da OS.
- **RN-11:** o cadastro deve verificar duplicidade de CPF/CNPJ e placa nos dados existentes.
- **RN-12:** na inclusão, o Item do Serviço fica `RESERVADO` se houver saldo para sua quantidade total ou `PENDENTE` se não houver; após o recebimento integral do Pedido de Compra, `PENDENTE → RESERVADO`; durante execução, `RESERVADO → UTILIZADO`. Durante cada diagnóstico, antes de enviar o orçamento daquela rodada, um item ligado a um serviço ainda não aprovado pode passar a `CANCELADO`; a reserva volta ao saldo livre ou a pendência é removida. Enquanto a composição enviada aguarda decisão, ela fica congelada. A recusa do orçamento inicial cancela os itens ainda ativos e finaliza a OS; a recusa de um adicional cancela somente esse serviço e seus itens.
- **RN-13:** a priorização de OS aprovadas é manual e opcional. O atendente define a ordem conforme decisões externas ao sistema; o sistema não aplica critérios nem pontuação automática. A OS pode iniciar execução sem ter sido priorizada.

## 5. Pendências para validação

- Detalhar os fatos de negócio disponíveis no histórico e sua consulta a partir dos dados transacionais, revisões de auditoria e logs da aplicação.
- Reavaliar os vínculos impeditivos de exclusão de clientes, veículos e itens de estoque ao introduzir novas referências; os vínculos atuais estão descritos no modelo de domínio e no inventário de estoque.

Os detalhes e documentos relacionados estão em [Pontos em aberto](pontos-abertos.md).

## 6. Critérios de aceite do fluxo principal

O fluxo principal estará atendido quando for possível demonstrar, por API, que:

1. Um atendente localiza ou cadastra cliente e veículo válidos e cria uma OS com serviços solicitados.
2. Peças e insumos são reservados integralmente no momento da inclusão quando há saldo suficiente; se faltar qualquer quantidade, o Item do Serviço inteiro fica pendente, sem redução do saldo. Antes de enviar cada orçamento, o cancelamento devolve reservas ou remove pendências. Um Pedido de Compra integral só pode ser gerado para item pendente cujo Serviço da OS de origem esteja aprovado; seu recebimento reserva a quantidade para o Item do Serviço de origem. O consumo não desconta o saldo novamente.
3. O sistema gera o orçamento, o disponibiliza ao cliente e registra sua aprovação ou rejeição.
4. Uma OS aprovada percorre os status previstos até ser finalizada e entregue, sem permitir início da execução antes da aprovação. A OS pode iniciar execução com pendências, mas serviços que dependam dos itens pendentes permanecem bloqueados.
5. O cliente autentica-se, consulta apenas suas próprias OS por API e acompanha por SSE as mudanças de status das ordens e a inclusão, decisão, início ou conclusão de seus serviços.
6. A administração lista e detalha OS, recupera atendimentos anteriores por cliente e veículo, mantém os cadastros e consulta o indicador de tempo médio de execução.
7. Um Serviço da OS adicional `PENDENTE` ou `RECUSADO` não pode ser executado nem integrar o valor aprovado; a decisão do cliente fica registrada.
8. A rejeição do orçamento inicial finaliza a OS e cancela seus itens reservados ou pendentes, que permanecem registrados; reservas voltam ao saldo livre. Nenhum Pedido de Compra pode ser gerado para esses itens, pois seus Serviços da OS não foram aprovados. Alterações no catálogo não modificam serviços e orçamentos já registrados.
9. Toda Conta criada exige troca da senha inicial antes de outras operações; uma Conta de cliente criada pelo atendente permite consultar e decidir somente nas OS vinculadas ao Cliente associado.
