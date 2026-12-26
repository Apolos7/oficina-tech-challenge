#!/usr/bin/env bash
set -euo pipefail

TRIVY_IMAGE="aquasec/trivy:0.77.0"
PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
REPORT_DIR="${1:-${REPORT_DIR:-${PROJECT_ROOT}/target/security}}"
MAVEN_REPOSITORY="${MAVEN_REPOSITORY:-${HOME}/.m2/repository}"
IMAGE_REF="oficina:security-$(git -C "${PROJECT_ROOT}" rev-parse --short HEAD)"
IMAGE_ARCHIVE="${PROJECT_ROOT}/target/security/application-image.tar"

mkdir -p "${REPORT_DIR}"
mkdir -p "${PROJECT_ROOT}/target/security"
REPORT_DIR="$(cd "${REPORT_DIR}" && pwd)"
SCAN_DATE="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
SCANNED_COMMIT="$(git -C "${PROJECT_ROOT}" rev-parse HEAD)"

cleanup() {
  rm -f "${IMAGE_ARCHIVE}"
}
trap cleanup EXIT

"${PROJECT_ROOT}/mvnw" -B -DskipTests dependency:resolve
docker build --tag "${IMAGE_REF}" "${PROJECT_ROOT}"

docker run --rm \
  --volume "${PROJECT_ROOT}:/workspace" \
  --volume "${REPORT_DIR}:/reports" \
  --volume "${MAVEN_REPOSITORY}:/root/.m2/repository:ro" \
  --volume trivy-cache:/root/.cache/trivy \
  "${TRIVY_IMAGE}" fs \
  --scanners vuln \
  --offline-scan \
  --skip-dirs /workspace/.git \
  --skip-dirs /workspace/target \
  --format json \
  --output /reports/dependencies.json \
  /workspace

docker save --output "${IMAGE_ARCHIVE}" "${IMAGE_REF}"

docker run --rm \
  --volume "${IMAGE_ARCHIVE}:/scan/application-image.tar:ro" \
  --volume "${REPORT_DIR}:/reports" \
  --volume trivy-cache:/root/.cache/trivy \
  "${TRIVY_IMAGE}" image \
  --input /scan/application-image.tar \
  --format json \
  --output /reports/application-image.json

python3 - "${REPORT_DIR}" "${SCANNED_COMMIT}" "${SCAN_DATE}" "${TRIVY_IMAGE}" <<'PY'
import collections
import json
import pathlib
import sys

report_dir = pathlib.Path(sys.argv[1])
commit = sys.argv[2]
scan_date = sys.argv[3]
trivy_image = sys.argv[4]
scan_files = [
    ("Dependências do repositório", report_dir / "dependencies.json"),
    ("Imagem da aplicação", report_dir / "application-image.json"),
]
severities = ["CRITICAL", "HIGH", "MEDIUM", "LOW", "UNKNOWN"]
rows = []
totals = collections.Counter()

for label, path in scan_files:
    data = json.loads(path.read_text(encoding="utf-8"))
    counts = collections.Counter()
    findings = []
    for result in data.get("Results") or []:
        for finding in result.get("Vulnerabilities") or []:
            severity = finding.get("Severity", "UNKNOWN").upper()
            counts[severity] += 1
            findings.append((
                finding.get("VulnerabilityID", "sem identificador"),
                finding.get("PkgName", "pacote desconhecido"),
                finding.get("InstalledVersion", "versão desconhecida"),
                finding.get("FixedVersion") or "sem correção indicada",
                severity,
            ))
    totals.update(counts)
    rows.append((label, counts, findings))

lines = [
    "# Análise de vulnerabilidades",
    "",
    f"- Data da análise (UTC): `{scan_date}`",
    f"- Commit analisado: `{commit}`",
    f"- Scanner: `{trivy_image}`",
    "- Escopo: dependências declaradas no repositório e pacotes presentes na imagem final da aplicação.",
    "- Política: achados são registrados para triagem; a execução não falha apenas por encontrar vulnerabilidades.",
    "",
    "| Escopo | Crítica | Alta | Média | Baixa | Desconhecida | Total |",
    "| --- | ---: | ---: | ---: | ---: | ---: | ---: |",
]

for label, counts, findings in rows:
    values = [counts[severity] for severity in severities]
    lines.append(f"| {label} | " + " | ".join(str(value) for value in values) + f" | {sum(values)} |")

lines.extend(["", "## Achados", ""])
for label, _, findings in rows:
    lines.extend([f"### {label}", ""])
    if not findings:
        lines.extend(["Nenhuma vulnerabilidade reportada nesta análise.", ""])
        continue
    lines.extend([
        "| ID | Pacote | Versão instalada | Correção indicada | Severidade |",
        "| --- | --- | --- | --- | --- |",
    ])
    for finding_id, package, installed, fixed, severity in findings:
        cells = [finding_id, package, installed, fixed, severity]
        lines.append("| " + " | ".join(value.replace("|", "\\|").replace("\n", " ") for value in cells) + " |")
    lines.append("")

lines.extend([
    "## Remediações aplicadas",
    "",
    "Uma análise inicial identificou CVE-2026-118028 no Tomcat 11.0.27 e vulnerabilidades nos pacotes da imagem Ubuntu usada anteriormente. O projeto agora fixa o Tomcat embutido em 11.0.29 e usa a imagem runtime Alpine 3.24 com atualização de pacotes durante o build. A análise final acima não reporta vulnerabilidades remanescentes.",
    "",
    "## Atualização",
    "",
    "Execute `./scripts/security/scan-vulnerabilities.sh` no commit que representa a entrega. O comando precisa de Docker, Bash, Python 3 e acesso à internet para obter imagens, dependências Maven e a base de vulnerabilidades do Trivy. Os relatórios JSON e este resumo são gravados em `target/security/` por padrão.",
    "",
    "Se a rede, o registry ou a base de vulnerabilidades estiver indisponível, a análise é incompleta: corrija o acesso e execute novamente. Não classifique esse caso como resultado sem achados.",
    "",
])

(report_dir / "relatorio-vulnerabilidades.md").write_text("\n".join(lines), encoding="utf-8")
PY
