# Orientações para agentes

## Modelagem de domínio

- Evite domínio anêmico: coloque comportamentos, validações e invariantes nas entidades, objetos de valor ou raízes de agregado que detêm os dados e a responsabilidade da regra.
- Use as raízes como ponto de entrada para alterações de seus componentes internos. Não permita que outros objetos alterem diretamente seu estado.
- Aplique a Lei de Demeter: peça ao objeto responsável que execute ou responda à operação, em vez de navegar por seus objetos internos ou coleções para executar suas regras. Por exemplo, prefira `cliente.possuiVeiculo(id)` a percorrer `cliente.veiculos()` para verificar o vínculo.
- A camada de aplicação coordena casos de uso, consultas e transações entre agregados; não concentre nela regras que pertencem naturalmente ao domínio. Use serviços de domínio quando uma regra não pertencer naturalmente a uma única entidade ou objeto de valor.
- Preserve os limites dos agregados e prefira referências por identificador entre eles. Adaptadores, persistência e frameworks não devem vazar para o domínio.
- Cubra regras e invariantes com testes de comportamento, incluindo operações inválidas e garantia de que elas não alteram o estado. Consultas, DTOs e acesso a valores não precisam ser transformados artificialmente em comportamento.

## Transações

- Marque casos de uso de escrita com `@TransacaoDeEscrita` e consultas com `@TransacaoDeLeitura` na camada de aplicação. Preserve a propagação transacional entre repositórios e casos de uso coordenados; não substitua essa política por transações declaradas diretamente nos adaptadores.

## Testes de integração

- Escreva testes de integração como `*IT` e execute-os com `mvn verify`, usando H2 e as migrations da aplicação. Os testes não devem exigir uma instância PostgreSQL local; isole o schema quando houver concorrência ou compartilhamento de estado entre cenários.

## Comentários no código

- Não adicione comentários no código, incluindo Javadoc, a menos que sejam solicitados explicitamente. Prefira nomes claros e comportamentos que expressem sua intenção.

## Imports

- Use declarações `import` para referenciar tipos no código, em vez de nomes totalmente qualificados inline. Mantenha o nome totalmente qualificado apenas quando necessário para resolver um conflito de nomes.
