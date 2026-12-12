#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../docs/arquitetura/c4"
shopt -s nullglob
fontes=(*.mmd)
if (( ${#fontes[@]} == 0 )); then
  echo "Nenhum diagrama .mmd encontrado em $PWD." >&2
  exit 1
fi

if [[ -z ${PUPPETEER_EXECUTABLE_PATH:-} ]] && navegador=$(command -v google-chrome || command -v chromium); then
  export PUPPETEER_EXECUTABLE_PATH="$navegador"
fi

temporario=$(mktemp -d .c4.XXXXXXXX)
trap 'rm -rf -- "$temporario"' EXIT
trap 'exit 1' HUP INT TERM

for fonte in "${fontes[@]}"; do
  svg="${fonte%.mmd}.svg"
  printf 'Gerando %s\n' "$svg"
  npx --yes --prefer-offline --package=@mermaid-js/mermaid-cli@11.12.0 --package=mermaid@11.17.2 \
    mmdc -i "./$fonte" -o "$temporario/$svg" -b white

  if [[ ! -s "$temporario/$svg" ]]; then
    echo "O Mermaid CLI não gerou a imagem de $fonte." >&2
    exit 1
  fi
  sed 's/^<svg /<svg xml:space="preserve" /' "$temporario/$svg" > "$temporario/normalizado"
  mv -- "$temporario/normalizado" "$temporario/$svg"
done

for fonte in "${fontes[@]}"; do
  svg="${fonte%.mmd}.svg"
  if ! cmp -s -- "$temporario/$svg" "$svg"; then
    mv -- "$temporario/$svg" "./$svg"
    printf 'Atualizado %s\n' "$svg"
  fi
done
