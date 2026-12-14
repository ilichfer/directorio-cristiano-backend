<#
.SYNOPSIS
  Borra las tiendas y cuentas de ejemplo del directorio (ver limpiar-datos-demo.sql).

.DESCRIPTION
  Sin -Aplicar es un simulacro: muestra que se borraria y no toca nada.
  Con -Aplicar pide confirmacion y borra. La contrasena se toma de $env:DB_PASSWORD
  (o $env:PGPASSWORD); si no esta, psql la pide.

.EXAMPLE
  .\scripts\limpiar-datos-demo.ps1
  .\scripts\limpiar-datos-demo.ps1 -Aplicar
  .\scripts\limpiar-datos-demo.ps1 -DbHost mi-servidor.com -Usuario app -BaseDatos directorio_cristiano -Aplicar
#>
param(
    [switch]$Aplicar,
    [switch]$SinConfirmar,
    [string]$DbHost = $(if ($env:DB_HOST) { $env:DB_HOST } else { "localhost" }),
    [int]$Puerto = $(if ($env:DB_PORT) { [int]$env:DB_PORT } else { 5432 }),
    [string]$BaseDatos = $(if ($env:DB_NAME) { $env:DB_NAME } else { "directorio_cristiano" }),
    [string]$Usuario = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "postgres" })
)

$ErrorActionPreference = "Stop"

$psql = (Get-Command psql -ErrorAction SilentlyContinue).Source
if (-not $psql) {
    $psql = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\psql.exe" -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $psql) { throw "No se encontro psql. Instala el cliente de PostgreSQL o agregalo al PATH." }

if ($env:DB_PASSWORD -and -not $env:PGPASSWORD) { $env:PGPASSWORD = $env:DB_PASSWORD }
$env:PGCLIENTENCODING = "UTF8"

if ($Aplicar -and -not $SinConfirmar) {
    Write-Host "Se BORRARAN las tiendas y cuentas de ejemplo de '$BaseDatos' en ${DbHost}:$Puerto." -ForegroundColor Yellow
    Write-Host "Primero corre sin -Aplicar para revisar la lista." -ForegroundColor Yellow
    $respuesta = Read-Host "Escribe BORRAR para continuar"
    if ($respuesta -ne "BORRAR") { Write-Host "Cancelado."; exit 1 }
}

$sql = Join-Path $PSScriptRoot "limpiar-datos-demo.sql"
$aplicarValor = if ($Aplicar) { "true" } else { "false" }

& $psql -h $DbHost -p $Puerto -U $Usuario -d $BaseDatos -X -q -v "aplicar=$aplicarValor" -f $sql
exit $LASTEXITCODE
