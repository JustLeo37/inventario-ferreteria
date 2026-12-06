#!/usr/bin/env bash
# =====================================================================
# SIGEF - Restaurar la base 'ferreteria' desde un respaldo .sql
# ---------------------------------------------------------------------
# Uso:
#   ./database/backup/restaurar.sh                       # el mas reciente
#   ./database/backup/restaurar.sh ruta/al/respaldo.sql
#   FORZAR=1 ./database/backup/restaurar.sh ...          # sin preguntar
#
# Pasos: verifica la huella SHA-256, pide confirmacion, carga el respaldo
# (se detiene en el primer error) y ejecuta 04_verificar_integridad.sql.
# Detener la API antes de restaurar.
# =====================================================================
set -euo pipefail

# sha256sum en Linux, shasum en macOS
if command -v sha256sum >/dev/null 2>&1; then SHA=(sha256sum); else SHA=(shasum -a 256); fi

DB_USERNAME="${DB_USERNAME:-sigef_app}"
DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-3306}"
DB_NAME="${DB_NAME:-ferreteria}"
DIR="$(cd "$(dirname "$0")" && pwd)"

ARCHIVO="${1:-}"
if [[ -z "$ARCHIVO" ]]; then
    ARCHIVO="$(ls -1 "$DIR"/respaldos/sigef_"${DB_NAME}"_*.sql 2>/dev/null | sort -r | head -n 1 || true)"
    [[ -n "$ARCHIVO" ]] || { echo "No hay respaldos en $DIR/respaldos. Indique el archivo." >&2; exit 1; }
fi
[[ -f "$ARCHIVO" ]] || { echo "No existe $ARCHIVO" >&2; exit 1; }

# 1. Huella SHA-256
if [[ -f "$ARCHIVO.sha256" ]]; then
    ( cd "$(dirname "$ARCHIVO")" && "${SHA[@]}" -c --quiet "$(basename "$ARCHIVO").sha256" ) \
        || { echo "ERROR: la huella SHA-256 no coincide; el respaldo fue modificado o esta danado." >&2; exit 1; }
    echo "Huella SHA-256 correcta."
else
    echo "AVISO: no existe $ARCHIVO.sha256; no se puede comprobar el archivo."
fi

# 2. Confirmacion
if [[ "${FORZAR:-0}" != "1" ]]; then
    echo
    echo "Se restaurara '$DB_NAME' en $DB_HOST:$DB_PORT desde:"
    echo "  $ARCHIVO"
    echo "Las tablas actuales seran REEMPLAZADAS por las del respaldo."
    read -r -p "Escriba SI para continuar: " R
    [[ "$R" == "SI" ]] || { echo "Restauracion cancelada."; exit 1; }
fi

if [[ -z "${DB_PASSWORD:-}" ]]; then
    read -r -s -p "Clave de MySQL para '$DB_USERNAME': " DB_PASSWORD
    echo
fi

OPCIONES="$(mktemp)"
chmod 600 "$OPCIONES"
trap 'rm -f "$OPCIONES"' EXIT
CLAVE_ESC="${DB_PASSWORD//\\/\\\\}"
CLAVE_ESC="${CLAVE_ESC//\"/\\\"}"
cat > "$OPCIONES" <<EOF
[client]
user="$DB_USERNAME"
password="$CLAVE_ESC"
host="$DB_HOST"
port=$DB_PORT
EOF

# 3. Restaurar (el respaldo incluye CREATE DATABASE IF NOT EXISTS y USE)
echo "Restaurando ..."
mysql --defaults-extra-file="$OPCIONES" --default-character-set=utf8mb4 < "$ARCHIVO"
echo "Restauracion completada."

# 4. Verificacion de integridad
VERIF="$DIR/../scripts/04_verificar_integridad.sql"
if [[ -f "$VERIF" ]]; then
    echo
    echo "Verificacion de integridad:"
    mysql --defaults-extra-file="$OPCIONES" --default-character-set=utf8mb4 -t "$DB_NAME" < "$VERIF"
fi
