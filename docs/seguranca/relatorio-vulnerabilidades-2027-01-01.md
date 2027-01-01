# Análise de vulnerabilidades — 1º de janeiro de 2027

## Escopo e identificação

- Commit analisado: `1cd09d29d6afe5e5468dc992ddefc9b0bd9e1907`.
- Imagem construída do Dockerfile desse commit: ID local `sha256:aaeb8f3e6e087c1d938dfbbd36fa7ea03d88934c4181cb180421e396a87c1075`.
- Base de execução declarada: `eclipse-temurin:27-jre-alpine-3.24`; o inventário da imagem identificou Alpine 3.24.4.
- Ferramenta: Trivy `0.69.3`, fixada pelo digest `sha256:bcc376de8d77cfe086a917230e818dc9f8528e3c852f7b1aff648949b6258d1c`.
- Banco de vulnerabilidades: versão 2, atualizada em `2026-12-31T07:08:14Z`. Base Java: versão 1, atualizada em `2026-12-31T01:04:18Z`.
- Alvos: grafo Maven resolvido com cache local e imagem final, incluindo pacotes do sistema e bibliotecas Java.

## Resultado

O scanner não registrou ocorrências de vulnerabilidade nos alvos analisados. Os resultados representam o conteúdo do commit e as bases identificadas acima; não comprovam ausência de falhas desconhecidas nem substituem análise de código ou revisão de segurança.

| Alvo | Pacotes identificados | Críticas | Altas | Médias | Baixas | Total |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Dependências Maven | 97 | 0 | 0 | 0 | 0 | 0 |
| Pacotes do sistema Alpine | 44 | 0 | 0 | 0 | 0 | 0 |
| Bibliotecas Java na imagem | 86 | 0 | 0 | 0 | 0 | 0 |

O relatório de 25/12/2026 registrou 170 ocorrências na imagem Ubuntu após corrigir o Tomcat (11 altas, 154 médias e 5 baixas). A imagem desta análise usa Alpine e uma base de vulnerabilidades posterior. Os resultados mostram a redução observada pelo Trivy, mas a mudança de distribuição e de data da base impede tratar os números como uma comparação controlada de uma única variável.

## Validação da imagem

O Dockerfile construiu a imagem com o runtime `eclipse-temurin:27-jre-alpine-3.24` e executou `apk upgrade --no-cache` durante o build. A suíte Maven completa no branch passou antes da análise da imagem: 87 testes unitários e 105 de integração. Também executei a aplicação em um projeto Docker Compose isolado com PostgreSQL 19: a verificação HTTP `/actuator/health` respondeu `UP` e o login do administrador inicial emitiu um JWT Bearer. O scanner executou `git archive` sobre o commit identificado, analisou o POM com as versões resolvidas e analisou a imagem construída; ambos os alvos continham inventário de pacotes.

O scanner grava os JSON, logs, metadados das bases e ID local da imagem em `target/analise-vulnerabilidades/`. Esse diretório é local e ignorado pelo Git; o registro deste relatório preserva os dados reproduzíveis principais sem adicionar resultados gerados pelo ambiente.

## Reproduzir

Na raiz do checkout, com JDK 27, Docker, Git, Bash, Python 3, `tar`, acesso às imagens e um cache Maven resolvido:

```bash
./mvnw -B -DskipTests dependency:go-offline
./scripts/analisar-vulnerabilidades.sh 1cd09d29d6afe5e5468dc992ddefc9b0bd9e1907
```

O script usa o commit informado, constrói uma imagem temporária com `--pull`, analisa dependências e runtime e remove a imagem e os arquivos temporários ao final. `MAVEN_REPO_LOCAL` indica outro cache Maven e `TRIVY_CACHE_DIR` permite reutilizar um cache do Trivy. Em WSL com Docker Desktop, `DOCKER_BIN` pode apontar para `docker.exe`; o script converte os caminhos montados para o formato Windows.

## Manutenção

Repetir a análise após atualizar o runtime, o JDK, dependências ou o banco de vulnerabilidades. Avaliar cada novo achado conforme severidade, possibilidade de correção, compatibilidade e suporte do fornecedor. A atualização ampla do runtime deve continuar acompanhada da suíte de testes e de uma validação de inicialização da aplicação.
