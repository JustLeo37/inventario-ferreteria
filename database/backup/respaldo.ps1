<#
.SYNOPSIS
    Respaldo completo de la base de datos 'ferreteria' (SIGEF) con mysqldump.

.DESCRIPTION
    Genera database/backup/respaldos/sigef_ferreteria_AAAAMMDD_HHMMSS.sql
    con la estructura y los datos de todas las tablas, mas un archivo .sha256
    para comprobar que el respaldo no se modifico. Conserva solo los N
    respaldos mas recientes.

    La clave se toma de la variable de entorno DB_PASSWORD (la misma que usa
    la API). Si no esta definida, se pide por teclado. La clave nunca se
    escribe en la linea de comandos: se pasa a mysqldump en un archivo
    temporal que se borra al terminar.

.EXAMPLE
    $env:DB_PASSWORD = "tu_clave"
    .\database\backup\respaldo.ps1

.EXAMPLE
    .\database\backup\respaldo.ps1 -Usuario root -Conservar 10
#>
param(
    [string]$Servidor  = "localhost",
    [int]   $Puerto    = 3306,
    [string]$Usuario   = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "sigef_app" }),
    [string]$BaseDatos = "ferreteria",
    [string]$Carpeta   = (Join-Path $PSScriptRoot "respaldos"),
    [int]   $Conservar = 7,
    [string]$MysqlBin  = ""
)

$ErrorActionPreference = "Stop"

function Buscar-Ejecutable([string]$nombre) {
    if ($MysqlBin) {
        $ruta = Join-Path $MysqlBin "$nombre.exe"
        if (Test-Path $ruta) { return $ruta }
    }
    $cmd = Get-Command $nombre -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $candidato = Get-ChildItem "C:\Program Files\MySQL\MySQL Server *\bin\$nombre.exe" -ErrorAction SilentlyContinue |
                 Sort-Object FullName -Descending | Select-Object -First 1
    if ($candidato) { return $candidato.FullName }
    throw "No se encontro $nombre. Agregue la carpeta bin de MySQL al PATH o use -MysqlBin 'C:\Program Files\MySQL\MySQL Server 8.0\bin'"
}

function Obtener-Clave {
    if ($env:DB_PASSWORD) { return $env:DB_PASSWORD }
    $segura = Read-Host "Clave de MySQL para '$Usuario'" -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

$mysqldump = Buscar-Ejecutable "mysqldump"
New-Item -ItemType Directory -Force -Path $Carpeta | Out-Null

$marca   = Get-Date -Format "yyyyMMdd_HHmmss"
$archivo = Join-Path $Carpeta "sigef_${BaseDatos}_$marca.sql"

# Archivo de opciones temporal con las credenciales (solo lectura del usuario actual)
$clave = Obtener-Clave
$opciones = [IO.Path]::GetTempFileName()
$claveEscapada = $clave.Replace('\', '\\').Replace('"', '\"')
@"
[client]
user="$Usuario"
password="$claveEscapada"
host="$Servidor"
port=$Puerto
"@ | Set-Content -Path $opciones -Encoding ASCII

try {
    Write-Host "Respaldando '$BaseDatos' en $archivo ..."
    # --single-transaction : copia consistente de tablas InnoDB sin bloquear la API
    # --no-tablespaces     : evita pedir el privilegio global PROCESS (MySQL 8)
    # --result-file        : escribe el archivo en UTF-8 sin pasar por PowerShell
    & $mysqldump "--defaults-extra-file=$opciones" `
        --single-transaction --quick --triggers --no-tablespaces `
        --add-drop-table --default-character-set=utf8mb4 `
        --databases $BaseDatos `
        "--result-file=$archivo"
    if ($LASTEXITCODE -ne 0) { throw "mysqldump termino con codigo $LASTEXITCODE" }
}
finally {
    Remove-Item $opciones -Force -ErrorAction SilentlyContinue
}

# Comprobar que el volcado termino completo
$ultimaLinea = Get-Content $archivo -Tail 1
if ($ultimaLinea -notmatch "Dump completed") {
    throw "El respaldo $archivo esta incompleto (no termina con 'Dump completed')."
}

# Huella SHA-256 para verificar el archivo antes de restaurar
$hash = (Get-FileHash $archivo -Algorithm SHA256).Hash.ToLower()
"$hash  $(Split-Path $archivo -Leaf)" | Set-Content -Path "$archivo.sha256" -Encoding ASCII

# Rotacion: conservar solo los N respaldos mas recientes
$viejos = Get-ChildItem $Carpeta -Filter "sigef_${BaseDatos}_*.sql" |
          Sort-Object Name -Descending | Select-Object -Skip $Conservar
foreach ($v in $viejos) {
    Remove-Item $v.FullName, "$($v.FullName).sha256" -Force -ErrorAction SilentlyContinue
    Write-Host "Eliminado respaldo antiguo: $($v.Name)"
}

$tamano = "{0:N1} KB" -f ((Get-Item $archivo).Length / 1KB)
Write-Host "Respaldo correcto: $archivo ($tamano)"
Write-Host "SHA-256: $hash"
