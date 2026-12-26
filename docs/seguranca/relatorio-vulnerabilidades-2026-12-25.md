# Análise de vulnerabilidades — 25 de dezembro de 2026

## Escopo e identificação

- Código inicial: commit `4adfb18a2400068e2cafd0ba11997d703bc01a25`.
- Código após a correção do Tomcat: commit `ef0ff112cf9ecb8f317135a83b9970b65e262ec9`. Este commit é ancestral do PR que entrega este relatório; a versão final da entrega deve ser analisada novamente.
- Execução do código corrigido: 26/12/2026 às 01:28 UTC. Imagem gerada: ID local `sha256:f9d50cf047a62b59a727d65a5e749eeb5c60db4cbc9ec97e0d298f708fccf7be`; base de execução `eclipse-temurin:27-jre`, resolvida para o digest `sha256:e75a6c838b4ae25e225bd1c3d9cec1e705a2f451ab766b14315b93882623267d`.
- Ferramenta: Trivy `0.69.3`, imagem fixada pelo digest `sha256:bcc376de8d77cfe086a917230e818dc9f8528e3c852f7b1aff648949b6258d1c`.
- Base de vulnerabilidades: versão 2, atualizada em `2026-12-25T19:14:42Z`; base Java: versão 1, atualizada em `2026-12-26T01:02:41Z`.
- Alvos: `pom.xml` e dependências resolvidas com o cache Maven, incluindo escopo de desenvolvimento; imagem de execução construída com o Dockerfile do commit, incluindo pacotes de sistema, bibliotecas Java e binários Go detectados.

## Resultado e situação

Os números são **ocorrências por pacote e vulnerabilidade**, não o número de CVEs distintos. Os resultados Maven e da imagem se sobrepõem e não devem ser somados.

| Alvo | Código | Críticas | Altas | Médias | Baixas |
| --- | --- | ---: | ---: | ---: | ---: |
| Dependências Maven | Inicial | 1 | 0 | 0 | 0 |
| Dependências Maven | Após correção | 0 | 0 | 0 | 0 |
| Imagem de execução | Inicial | 1 | 11 | 154 | 5 |
| Imagem de execução | Após correção | 0 | 11 | 154 | 5 |

No código corrigido, o scanner identificou 97 componentes Maven com versão resolvida, 106 pacotes Ubuntu, 86 bibliotecas Java e 11 componentes de um binário Go. As 170 ocorrências remanescentes na imagem correspondem a 73 CVEs distintos. Destas ocorrências, 115 foram marcadas pelo scanner como `fixed` e 55 como `affected` sem versão corrigida informada na base utilizada. O arquivo [achados-imagem-ef0ff11.tsv](achados-imagem-ef0ff11.tsv) contém todas as ocorrências, versões, situação e referências.

**A análise não está aprovada como livre de vulnerabilidades.** Nenhum dos achados remanescentes foi aceito como risco definitivo; sua avaliação e remediação estão na [issue #183](https://github.com/Apolos7/oficina-tech-challenge/issues/183).

### Correção aplicada

- **CVE-2026-118028 — crítica segundo o Trivy:** o commit inicial resolvia `org.apache.tomcat.embed:tomcat-embed-core` em `11.0.27`. O [aviso da Apache](https://lists.apache.org/thread/jkny14sj62px2hswp7fjk1s5889m5d5r) identifica a correção em `11.0.29` e classifica o problema como importante; o scanner utilizou severidade crítica. Não foi encontrada configuração de `RewriteValve` no código e na infraestrutura versionados, mas isso não comprova a configuração de ambientes externos.
- O `pom.xml` foi atualizado para Tomcat `11.0.30`; `core`, `el` e `websocket` foram resolvidos nessa versão. A nova verificação do Maven e da imagem não detectou esse CVE. A suíte da aplicação passou após a atualização.

### Pendências priorizadas

- **Ubuntu — 6 ocorrências altas:** CVE-2026-136270 em `libc-bin`, `libc-gconv-modules-extra`, `libc6` e `locales`, com correção indicada `2.43-2ubuntu2.8`; CVE-2026-150246 em `login.defs` e `passwd`, com correção indicada `1:4.17.4-2ubuntu3.2`. É necessário avaliar e atualizar a imagem-base ou seus pacotes, reconstruir e testar a aplicação. A presença do pacote não demonstra, por si só, exploração no ambiente.
- **Binário `usr/bin/pebble` — 5 ocorrências altas:** CVE-2026-97044, CVE-2026-97048, CVE-2026-97049, CVE-2026-97050 e CVE-2026-97053 na biblioteca Go `stdlib v1.27.3`. O scanner indica versões corrigidas na linha `1.27.5`. É necessário verificar o uso e a origem do binário e obter imagem ou binário atualizado; não foi comprovada exposição pela aplicação.
- **154 médias e 5 baixas:** permanecem no inventário detalhado. As 55 ocorrências sem versão corrigida informada exigem acompanhamento do fornecedor e avaliação de aplicabilidade; as demais têm correção informada e devem ser reavaliadas após a atualização da imagem-base.

Essas pendências foram separadas na #183 porque exigem avaliar a imagem-base e validar novamente a execução da aplicação. A existência de uma versão corrigida na base do scanner não garante, por si só, disponibilidade de uma imagem compatível ou ausência de regressões.

## Reproduzir na versão de entrega

Pré-requisitos: JDK 27, Docker com permissão para construir imagens, Git, Bash, Python 3, `tar`, cache Maven com dependências resolvidas e acesso às imagens, ao Maven e às bases do Trivy. Na raiz do checkout:

```bash
./mvnw -B -DskipTests dependency:go-offline
./scripts/analisar-vulnerabilidades.sh <commit-de-entrega>
```

O script usa `git archive` do commit informado, constrói uma imagem temporária com `--pull`, analisa o POM e a imagem e grava JSON, logs, metadados das bases e ID local da imagem em `target/analise-vulnerabilidades/<commit>-<data-utc>/`. Sem argumento, analisa `HEAD` **confirmado**, não alterações locais ainda sem commit. `MAVEN_REPO_LOCAL` permite indicar outro cache Maven absoluto; `TRIVY_CACHE_DIR` permite reutilizar um cache absoluto do Trivy. Esses diretórios são montados somente para a análise; o cache Maven é somente leitura. A imagem e os arquivos temporários criados pelo script são removidos ao final.

O Trivy retorna sucesso quando a análise conclui mesmo que haja vulnerabilidades: é obrigatório avaliar os JSON e o relatório antes da entrega. O script falha em erros de execução, versões Maven não resolvidas ou ausência dos pacotes esperados. Se um registro ou base externa não estiver acessível, não apresentar resultados parciais como aprovação; guardar o erro e repetir quando houver acesso. Revise os logs antes de compartilhá-los para evitar divulgar caminhos internos ou outras informações do ambiente.

## Limitações

- A análise detecta vulnerabilidades conhecidas nas bases consultadas; não comprova ausência de falhas, explorabilidade, configuração segura ou proteção contra problemas desconhecidos. Não substitui revisão de código, testes de segurança ou análise de segredos.
- A leitura do POM depende das versões e metadados resolvidos no Maven. A primeira tentativa sem cache gerou aviso de versões não determinadas; seu resultado vazio foi descartado. A execução registrada usou o cache e não apresentou esse aviso. Plugins e ferramentas externas ao grafo do POM e ao conteúdo da imagem não estão cobertos.
- O Trivy informou que Ubuntu `26.04` não consta de sua lista de fim de suporte e que algumas severidades vieram de outros fornecedores. Isso limita a interpretação do ciclo de suporte e pode resultar em avaliações diferentes das do fornecedor; consulte os avisos específicos antes de decidir a remediação.
- A imagem é construída de tags de base mutáveis; o ID e o digest acima identificam apenas esta execução. A base de vulnerabilidades também muda. Compare os resultados e revise a lista após atualizar o commit, as bases ou a imagem, especialmente antes da entrega.
