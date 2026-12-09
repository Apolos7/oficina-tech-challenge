#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 1 || ! $1 =~ ^[a-z]+([A-Z][a-z0-9]*)*$ ]]; then
  echo "Uso: $0 descricaoEmLowerCamelCase" >&2
  exit 1
fi

raiz=$(cd "$(dirname "$0")/.." && pwd)
diretorio="$raiz/src/main/resources/db/migration"
mkdir -p "$diretorio"
exec 9>"$raiz/.migration-create.lock"
flock -x 9
versao=$(date -u +%Y.%m.%d.%H.%M.%S)
if compgen -G "$diretorio/V${versao}__*.sql" > /dev/null; then
  echo "Já existe uma migration com a versão $versao; tente novamente." >&2
  exit 1
fi
arquivo="$diretorio/V${versao}__$1.sql"
(set -o noclobber; : > "$arquivo")
printf '%s\n' "$arquivo"
