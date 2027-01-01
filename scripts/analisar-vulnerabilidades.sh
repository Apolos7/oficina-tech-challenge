#!/usr/bin/env bash
set -euo pipefail

raiz=$(git rev-parse --show-toplevel)
commit=$(git -C "$raiz" rev-parse --verify "${1:-HEAD}^{commit}")
instante=$(date -u +%Y%m%dT%H%M%SZ)
resultado="$raiz/target/analise-vulnerabilidades/${commit:0:12}-$instante"
repositorio_maven=${MAVEN_REPO_LOCAL:-"$HOME/.m2/repository"}
trivy='aquasec/trivy:0.69.3@sha256:bcc376de8d77cfe086a917230e818dc9f8528e3c852f7b1aff648949b6258d1c'
temporario=$(mktemp -d "${TMPDIR:-/tmp}/oficina-vulnerabilidades.XXXXXXXX")
cache=${TRIVY_CACHE_DIR:-"$temporario/cache"}
imagem="oficina-analise-vulnerabilidades:${commit:0:12}-$$"
docker_cli=${DOCKER_BIN:-docker}

volume_host() {
    if [[ "$docker_cli" == *.exe ]]; then
        wslpath -w "$1"
    else
        printf '%s' "$1"
    fi
}

limpar() {
    "$docker_cli" image rm "$imagem" >/dev/null 2>&1 || true
    rm -rf -- "$temporario"
}
trap limpar EXIT

if [[ ! -d "$repositorio_maven" ]]; then
    printf 'Cache Maven não encontrado: %s\n' "$repositorio_maven" >&2
    exit 1
fi

mkdir -p "$resultado" "$temporario/fonte" "$cache"
git -C "$raiz" archive "$commit" | tar -x -C "$temporario/fonte"
printf 'commit=%s\ndata_utc=%s\nscanner=%s\n' "$commit" "$instante" "$trivy" > "$resultado/metadados.txt"

docker_source=$(volume_host "$temporario/fonte")
docker_maven=$(volume_host "$repositorio_maven")
docker_cache=$(volume_host "$cache")
"$docker_cli" run --rm -e HOME=/tmp -v "$docker_source:/projeto:ro" \
    -v "$docker_maven:/tmp/.m2/repository:ro" \
    -v "$docker_cache:/cache" "$trivy" \
    fs --cache-dir /cache --scanners vuln --include-dev-deps --list-all-pkgs --skip-version-check --format json /projeto \
    > "$resultado/dependencias.json" 2> "$resultado/dependencias.log"
if grep -q 'Dependency version cannot be determined' "$resultado/dependencias.log"; then
    printf 'Análise de dependências incompleta: versões não resolvidas. Consulte %s\n' "$resultado/dependencias.log" >&2
    exit 1
fi
python3 - "$resultado/dependencias.json" <<'PY'
import json, sys
with open(sys.argv[1], encoding="utf-8") as stream:
    results = json.load(stream).get("Results", [])
packages = [p for r in results if r.get("Type") == "pom" for p in r.get("Packages", [])]
if not packages or any(not p.get("Version") for p in packages):
    raise SystemExit("Análise Maven incompleta: pacotes ou versões ausentes")
PY

"$docker_cli" build --pull -t "$imagem" "$docker_source" > "$resultado/build.log" 2>&1
"$docker_cli" image inspect "$imagem" --format 'imagem_id={{.Id}}' >> "$resultado/metadados.txt"
docker_tar=$(volume_host "$temporario/imagem.tar")
"$docker_cli" save -o "$docker_tar" "$imagem"
docker_image=$(volume_host "$temporario/imagem.tar")
"$docker_cli" run --rm -e HOME=/tmp -v "$docker_image:/entrada/imagem.tar:ro" \
    -v "$docker_cache:/cache" "$trivy" \
    image --cache-dir /cache --input /entrada/imagem.tar --scanners vuln --list-all-pkgs --skip-version-check --format json \
    > "$resultado/imagem.json" 2> "$resultado/imagem.log"
python3 - "$resultado/imagem.json" <<'PY'
import json, sys
with open(sys.argv[1], encoding="utf-8") as stream:
    results = json.load(stream).get("Results", [])
if not any(r.get("Class") == "os-pkgs" and r.get("Packages") for r in results):
    raise SystemExit("Análise da imagem incompleta: pacotes do sistema não identificados")
if not any(r.get("Type") == "jar" and r.get("Packages") for r in results):
    raise SystemExit("Análise da imagem incompleta: bibliotecas Java não identificadas")
PY

cp "$cache/db/metadata.json" "$resultado/base-vulnerabilidades.json"
cp "$cache/java-db/metadata.json" "$resultado/base-java.json"
printf 'Análise concluída. Os achados precisam ser avaliados: %s\n' "$resultado"
