# Análise de vulnerabilidades

- Data da análise (UTC): `2026-12-26T01:40:15Z`
- Commit analisado: `378abd64da0eb1f51229be2cb6472c818032a247`
- Scanner: `aquasec/trivy:0.77.0`
- Escopo: dependências declaradas no repositório e pacotes presentes na imagem final da aplicação.
- Política: achados são registrados para triagem; a execução não falha apenas por encontrar vulnerabilidades.

| Escopo | Crítica | Alta | Média | Baixa | Desconhecida | Total |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Dependências do repositório | 0 | 0 | 0 | 0 | 0 | 0 |
| Imagem da aplicação | 0 | 0 | 0 | 0 | 0 | 0 |

## Achados

### Dependências do repositório

Nenhuma vulnerabilidade reportada nesta análise.

### Imagem da aplicação

Nenhuma vulnerabilidade reportada nesta análise.

## Remediações aplicadas

Uma análise inicial identificou CVE-2026-118028 no Tomcat 11.0.27 e vulnerabilidades nos pacotes da imagem Ubuntu usada anteriormente. O projeto agora fixa o Tomcat embutido em 11.0.29 e usa a imagem runtime Alpine 3.24 com atualização de pacotes durante o build. A análise final acima não reporta vulnerabilidades remanescentes.

## Atualização

Execute `./scripts/security/scan-vulnerabilities.sh` no commit que representa a entrega. O comando precisa de Docker, Bash, Python 3 e acesso à internet para obter imagens, dependências Maven e a base de vulnerabilidades do Trivy. Os relatórios JSON e este resumo são gravados em `target/security/` por padrão.

Se a rede, o registry ou a base de vulnerabilidades estiver indisponível, a análise é incompleta: corrija o acesso e execute novamente. Não classifique esse caso como resultado sem achados.
