#!/usr/bin/env bash
#
# Check de CI: prohíbe consultas SQL no parametrizadas / nativas.
#
# Objetivo: mantener el estándar actual (100% JPQL parametrizado con
# Spring Data o @Query con parámetros nombrados). Cualquier uso de
# `nativeQuery`, `createQuery`/`createNativeQuery` o concatenación de
# strings en consultas es una señal de alarma que debe bloquear el build.
#
# Uso:
#   bash scripts/check-sql-injection.sh
#   # exit 0 si todo limpio; exit 1 si encuentra infracciones.

set -u

BASE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SEARCH_DIR="$BASE_DIR/src/main/java"

if [[ ! -d "$SEARCH_DIR" ]]; then
  echo "ERROR: no existe $SEARCH_DIR" >&2
  exit 1
fi

# Patrones prohibidos (se busca en código Java de producción).
PATTERNS=(
  "nativeQuery"
  "createNativeQuery"
  "createQuery("
  "createSQLQuery"
)

FOUND=0
for pattern in "${PATTERNS[@]}"; do
  # grep -rn --include solo funciona sobre archivos; -R recorre recursivo.
  matches="$(grep -rn --include='*.java' "$pattern" "$SEARCH_DIR" 2>/dev/null || true)"
  if [[ -n "$matches" ]]; then
    FOUND=1
    echo "VIOLACIÓN: patrón '$pattern' detectado:"
    echo "$matches"
  fi
done

if [[ "$FOUND" -eq 0 ]]; then
  echo "OK: sin consultas nativas ni dinámicas en $SEARCH_DIR"
  exit 0
fi

echo "" >&2
echo "FAIL: se detectaron consultas SQL no parametrizadas. Revisa y usa JPQL parametrizado." >&2
exit 1