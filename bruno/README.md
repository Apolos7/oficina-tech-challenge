# Coleção Bruno da API da oficina

Esta coleção usa OpenCollection em YAML para manter requests, ambientes, exemplos e fluxos versionados em arquivos legíveis. Ela cobre os 46 mappings HTTP atuais da API e inclui três requests públicos auxiliares para health check, OpenAPI e Swagger UI. Abra a pasta `bruno/` no Bruno e selecione o ambiente `local`.

## Preparar o ambiente

1. Siga as instruções do [README principal](../README.md) para iniciar o PostgreSQL e a aplicação, configurar `SEGREDO_JWT` e provisionar a primeira conta administrativa.
2. Copie `.env.example` para `.env` e substitua as credenciais de desenvolvimento. O `.env` fica ignorado pelo Git.
3. Mantenha `BRUNO_ADMIN_USERNAME` e `BRUNO_ADMIN_PASSWORD` iguais às credenciais usadas no provisionamento da primeira conta. A senha inicial das contas operacionais deve ter pelo menos 12 caracteres.
4. Abra `bruno/` como uma coleção no Bruno e ative o ambiente `local`.

Os tokens e IDs retornados pela API são salvos como variáveis de execução depois de cada resposta bem-sucedida. Eles valem para a sessão atual do Bruno. Se reiniciar a sessão, faça login novamente e repita os requests de cadastro necessários.

## Fluxo sugerido

1. Execute `Autenticação / Login como administrador`.
2. Execute os três requests de criação em `Contas` para preparar as contas de atendente, mecânico e estoquista. A conta administrativa só possui escopos de gestão de contas.
3. Faça login com cada papel em `Autenticação` para salvar os tokens correspondentes.
4. Com o token de atendente, cadastre um cliente, veículo e serviço. Os IDs são salvos automaticamente.
5. Receba uma OS usando o serviço de catálogo cadastrado. Execute `Consultas de OS / Consultar ordem de serviço` para capturar o ID do serviço pertencente à OS.
6. Use os requests de diagnóstico e execução com o token de mecânico, os de estoque e compra com o token de estoquista e os de atendimento com o token de atendente.

O CPF/CNPJ e a placa do ambiente são exemplos; altere-os se já estiverem cadastrados no banco local. Os requests de exclusão podem retornar `409` quando o serviço ou item estiver vinculado a uma operação.

## Acesso de cliente e limites atuais

Os requests de aprovação/reprovação do orçamento e de aprovação/recusa de serviços adicionais estão incluídos. Eles usam `customerAccessToken`, que fica vazio porque a aplicação ainda não emite identidade de cliente nem concede o escopo `cliente:decidir-orcamento` a algum papel. Essas chamadas permanecem bloqueadas até essa decisão ser implementada.

A geração de pedido de compra exige uma pendência vinculada a serviço aprovado. Como as decisões de orçamento do cliente ainda estão bloqueadas, esse trecho da coleção está disponível para consulta e para uso quando houver um token de cliente autorizado, mas não forma hoje um fluxo completo executável a partir dos papéis operacionais.

## Conteúdo

- `Autenticação`: login para administrador, atendente, mecânico e estoquista.
- `Contas`: criação das contas operacionais e listagem de contas.
- `Clientes`, `Veículos` e `Serviços`: cadastro, consulta, atualização e exclusão disponíveis.
- `Estoque` e `Pedidos de compra`: catálogo de estoque, entradas, pendências e ciclo do pedido.
- `Ordens de serviço` e `Consultas de OS`: operações de recepção, diagnóstico, orçamento, execução, encerramento, entrega e consulta.
- `Documentação da API`: documento OpenAPI e Swagger UI públicos.
- `Actuator`: health check público da aplicação.
