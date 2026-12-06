#!/usr/bin/env bash
# =====================================================================
# SIGEF - Respaldo completo de la base 'ferreteria' con mysqldump
# ---------------------------------------------------------------------
# Uso:
#   export DB_PASSWORD="tu_clave"          # la misma que usa la API
#   ./database/backup/respaldo.sh
#
# Variables opcionales: DB_USERNAME (sigef_app), DB_HOST (localhost),
# DB_PORT (3306), DB_NAME (ferreteria), CONSERVAR (7 respaldos).
#
# Genera database/backup/respaldos/sigef_ferreteria_AAAAMMDD_HHMMSS.sql
# y su huella .sha256. La clave no aparece en la linea de comandos.
# =====================================================================
set -euo pipefail

# sha256sum en Linux, shasum en macOS
if command -v sha256sum >/dev/null 2>&1; then SHA=(sha256sum); else SHA=(shasum -a 256); fi

DB_USERNAME="${DB_USERNAME:-sigef_app}"
DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-3306}"
DB_NAME="${DB_NAME:-ferreteria}"
CONSERVAR="${CONSERVAR:-7}"
CARPETA="$(cd "$(dirname "$0")" && pwd)/respaldos"

if [[ -z "${DB_PASSWORD:-}" ]]; then
    read -r -s -p "Clave de MySQL para '$DB_USERNAME': " DB_PASSWORD
    echo
fi

mkdir -p "$CARPETA"
ARCHIVO="$CARPETA/sigef_${DB_NAME}_$(date +%Y%m%d_%H%M%S).sql"

# Archivo de opciones temporal (permisos 600) con las credenciales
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

echo "Respaldando '$DB_NAME' en $ARCHIVO ..."
# --single-transaction : copia consistente de InnoDB sin bloquear la API
# --no-tablespaces     : evita pedir el privilegio global PROCESS (MySQL 8)
mysqldump --defaults-extra-file="$OPCIONES" \
    --single-transaction --quick --triggers --no-tablespaces \
    --add-drop-table --default-character-set=utf8mb4 \
    --databases "$DB_NAME" \
    --result-file="$ARCHIVO"

# Comprobar que el volcado termino completo
if ! tail -n 1 "$ARCHIVO" | grep -q "Dump completed"; then
    echo "ERROR: el respaldo esta incompleto (no termina con 'Dump completed')." >&2
    exit 1
fi

# Huella SHA-256
( cd "$CARPETA" && "${SHA[@]}" "$(basename "$ARCHIVO")" > "$(basename "$ARCHIVO").sha256" )

# Rotacion: conservar solo los N mas recientes
ls -1 "$CARPETA"/sigef_"${DB_NAME}"_*.sql 2>/dev/null | sort -r | tail -n +"$((CONSERVAR + 1))" |
while read -r viejo; do
    rm -f "$viejo" "$viejo.sha256"
    echo "Eliminado respaldo antiguo: $(basename "$viejo")"
done

echo "Respaldo correcto: $ARCHIVO ($(du -h "$ARCHIVO" | cut -f1))"
echo "SHA-256: $(cut -d' ' -f1 "$ARCHIVO.sha256")"
