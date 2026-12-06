<#
.SYNOPSIS
    Restaura la base de datos 'ferreteria' (SIGEF) desde un respaldo .sql.

.DESCRIPTION
    1. Comprueba la huella SHA-256 del respaldo (si existe el .sha256).
    2. Pide confirmacion: la restauracion REEMPLAZA las tablas actuales.
    3. Carga el archivo con el cliente mysql (se detiene en el primer error).
    4. Ejecuta database/scripts/04_verificar_integridad.sql y muestra el resumen.

    Detener la API antes de restaurar para que no escriba durante el proceso.

.EXAMPLE
    # Restaura el respaldo mas reciente de database/backup/respaldos
    .\database\backup\restaurar.ps1

.EXAMPLE
    .\database\backup\restaurar.ps1 -Archivo .\database\backup\respaldos\sigef_ferreteria_20261205_190000.sql
#>
param(
    [string]$Archivo   = "",
    [string]$Servidor  = "localhost",
    [int]   $Puerto    = 3306,
    [string]$Usuario   = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "sigef_app" }),
    [string]$BaseDatos = "ferreteria",
    [string]$MysqlBin  = "",
    [switch]$Forzar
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

function Ejecutar-Mysql([string]$opciones, [string]$entrada, [string[]]$extra) {
    $argumentos = @("--defaults-extra-file=`"$opciones`"", "--default-character-set=utf8mb4") + $extra
    $p = Start-Process -FilePath $mysql -ArgumentList $argumentos `
                       -RedirectStandardInput $entrada -NoNewWindow -Wait -PassThru
    return $p.ExitCode
}

# 1. Elegir el respaldo
if (-not $Archivo) {
    $ultimo = Get-ChildItem (Join-Path $PSScriptRoot "respaldos") -Filter "sigef_${BaseDatos}_*.sql" -ErrorAction SilentlyContinue |
              Sort-Object Name -Descending | Select-Object -First 1
    if (-not $ultimo) { throw "No hay respaldos en database\backup\respaldos. Indique -Archivo." }
    $Archivo = $ultimo.FullName
}
$Archivo = (Resolve-Path $Archivo).Path

# 2. Verificar la huella SHA-256
$huella = "$Archivo.sha256"
if (Test-Path $huella) {
    $esperado = ((Get-Content $huella -TotalCount 1) -split '\s+')[0].ToLower()
    $actual   = (Get-FileHash $Archivo -Algorithm SHA256).Hash.ToLower()
    if ($esperado -ne $actual) { throw "La huella SHA-256 no coincide: el respaldo fue modificado o esta danado." }
    Write-Host "Huella SHA-256 correcta."
} else {
    Write-Warning "No existe $huella; no se puede comprobar la integridad del archivo."
}

# 3. Confirmar
if (-not $Forzar) {
    Write-Host ""
    Write-Host "Se restaurara '$BaseDatos' en $Servidor`:$Puerto desde:" -ForegroundColor Yellow
    Write-Host "  $Archivo" -ForegroundColor Yellow
    Write-Host "Las tablas actuales seran REEMPLAZADAS por las del respaldo." -ForegroundColor Yellow
    $r = Read-Host "Escriba SI para continuar"
    if ($r -ne "SI") { Write-Host "Restauracion cancelada."; exit 1 }
}

$mysql = Buscar-Ejecutable "mysql"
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
    # 4. Restaurar (el respaldo incluye CREATE DATABASE IF NOT EXISTS y USE)
    Write-Host "Restaurando ..."
    $codigo = Ejecutar-Mysql $opciones $Archivo @()
    if ($codigo -ne 0) { throw "mysql termino con codigo $codigo. La restauracion no se completo." }
    Write-Host "Restauracion completada." -ForegroundColor Green

    # 5. Verificar integridad
    $verificacion = Join-Path $PSScriptRoot "..\scripts\04_verificar_integridad.sql"
    if (Test-Path $verificacion) {
        Write-Host ""
        Write-Host "Verificacion de integridad:"
        $codigo = Ejecutar-Mysql $opciones (Resolve-Path $verificacion).Path @("-t", $BaseDatos)
        if ($codigo -ne 0) { Write-Warning "La verificacion termino con codigo $codigo." }
    }
}
finally {
    Remove-Item $opciones -Force -ErrorAction SilentlyContinue
}
