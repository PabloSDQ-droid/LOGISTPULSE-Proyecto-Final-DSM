#!/usr/bin/env bash
# Primero estructura y datos; despues las pruebas de privilegios.
set -euo pipefail
cd "$(dirname "$0")/.."
PSQL="${PSQL:-psql -h localhost -U lp -d logistpulse}"
shopt -s nullglob

# Aplicar estructura y datos en orden.
for f in sql/[0-9]*.sql; do
  case "$f" in
    *_tests.sql) continue ;;
  esac
  echo ">> $f"
  $PSQL -v ON_ERROR_STOP=1 -q -f "$f"
done

# Ejecutar las pruebas cuando todas las tablas ya existen.
for f in sql/[0-9]*_tests.sql; do
  echo ">> $f"
  $PSQL -v ON_ERROR_STOP=1 -q -f "$f"
done