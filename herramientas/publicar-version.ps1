# Publica una versión nueva de EmpeñosApp para que los teléfonos se actualicen solos.
# Uso (desde la carpeta del proyecto):
#   powershell -ExecutionPolicy Bypass -File herramientas\publicar-version.ps1 -Notas "Qué trae de nuevo"
# Sube el número de versión, arma el APK comprimido, lo sube al balde privado "versiones" de Supabase
# y deja ultima.json. La app pregunta al servidor al abrirse y ofrece "Actualizar".
param([string]$Notas = "")

$ErrorActionPreference = "Stop"
$raiz = Split-Path -Parent $PSScriptRoot
Set-Location $raiz

# --- Clave secreta de Supabase: se pide una sola vez y queda cifrada para este usuario de Windows ---
$carpetaClave = Join-Path $env:USERPROFILE ".empenos"
$archivoClave = Join-Path $carpetaClave "supabase-secreta.txt"
if (-not (Test-Path $archivoClave)) {
    New-Item -ItemType Directory -Force $carpetaClave | Out-Null
    $segura = Read-Host "Pega la clave secreta de Supabase (empieza por sb_secret_) y presiona Enter" -AsSecureString
    $segura | ConvertFrom-SecureString | Set-Content -Encoding ascii $archivoClave
}
$segura = Get-Content $archivoClave | ConvertTo-SecureString
$clave = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))

$propiedades = Get-Content (Join-Path $raiz "local.properties") | Where-Object { $_ -match "^supabase\.url=" }
if (-not $propiedades) { throw "Falta supabase.url en local.properties" }
$supabase = ($propiedades -split "=", 2)[1].Trim().TrimEnd("/")
$almacen = "$supabase/storage/v1"

# Las cabeceras van en un archivo temporal para que la clave no quede en la línea de comandos.
$cabeceras = Join-Path $env:TEMP ("empenos-" + [guid]::NewGuid() + ".txt")
Set-Content -Encoding ascii $cabeceras "apikey: $clave`r`nAuthorization: Bearer $clave"

function Pedir([string]$metodo, [string]$ruta, [string[]]$extra) {
    $salida = & curl.exe -s -w "`n%{http_code}" -X $metodo -H "@$cabeceras" @extra "$almacen$ruta"
    $lineas = @($salida)
    return @{ codigo = [int]$lineas[-1]; texto = ($lineas[0..($lineas.Count - 2)] -join "`n") }
}

try {
    # --- Número de versión ---
    $archivoVersion = Join-Path $raiz "app\version.properties"
    $textoVersion = Get-Content $archivoVersion -Raw
    $anterior = [int]([regex]::Match($textoVersion, "versionCode=(\d+)").Groups[1].Value)
    $nueva = $anterior + 1
    Set-Content -Encoding ascii -NoNewline $archivoVersion ($textoVersion -replace "versionCode=\d+", "versionCode=$nueva")
    Write-Host "Versión $anterior -> $nueva"

    # --- APK comprimido ---
    & .\gradlew.bat assembleRelease -q
    if ($LASTEXITCODE -ne 0) {
        Set-Content -Encoding ascii -NoNewline $archivoVersion $textoVersion
        throw "No se pudo armar el APK. La versión vuelve a $anterior."
    }
    $apk = Join-Path $raiz "app\build\outputs\apk\release\app-release.apk"
    $tamano = (Get-Item $apk).Length
    if ($tamano -gt 50MB) { throw "El APK pesa más de 50 MB y Supabase gratis no lo acepta." }
    $sha = (Get-FileHash -Algorithm SHA256 $apk).Hash.ToLower()
    $nombre = "empenos-$nueva.apk"

    # --- Balde privado (si ya existe, Supabase responde 400 o 409 y se sigue) ---
    $r = Pedir "POST" "/bucket" @("-H", "Content-Type: application/json", "-d", '{"id":"versiones","name":"versiones","public":false}')
    if ($r.codigo -ge 300 -and $r.texto -notmatch "already exists|Duplicate") { throw "No se pudo crear el balde: $($r.codigo) $($r.texto)" }

    Write-Host "Subiendo $nombre ($([math]::Round($tamano / 1MB, 1)) MB)..."
    $r = Pedir "POST" "/object/versiones/$nombre" @("-H", "Content-Type: application/vnd.android.package-archive", "-H", "x-upsert: true", "--data-binary", "@$apk")
    if ($r.codigo -ge 300) { throw "No se pudo subir el APK: $($r.codigo) $($r.texto)" }

    if (-not $Notas) { $Notas = (git log -1 --format=%s) -replace "^(feat|fix|chore|refactor):\s*", "" }
    $json = [ordered]@{
        versionCode = $nueva
        versionName = "1.$nueva"
        archivo = $nombre
        sha256 = $sha
        tamano = $tamano
        notas = $Notas
    } | ConvertTo-Json -Compress
    $archivoJson = Join-Path $env:TEMP "ultima.json"
    [IO.File]::WriteAllText($archivoJson, $json, (New-Object Text.UTF8Encoding $false))
    $r = Pedir "POST" "/object/versiones/ultima.json" @("-H", "Content-Type: application/json", "-H", "x-upsert: true", "-H", "Cache-Control: no-cache", "--data-binary", "@$archivoJson")
    if ($r.codigo -ge 300) { throw "No se pudo subir ultima.json: $($r.codigo) $($r.texto)" }

    # --- Se guardan solo las dos últimas versiones para no llenar el espacio gratis (1 GB) ---
    $r = Pedir "POST" "/object/list/versiones" @("-H", "Content-Type: application/json", "-d", '{"prefix":"","limit":100}')
    $viejos = @(($r.texto | ConvertFrom-Json) | ForEach-Object { $_.name } |
        Where-Object { $_ -match "^empenos-(\d+)\.apk$" -and [int]$Matches[1] -lt ($nueva - 1) })
    if ($viejos.Count -gt 0) {
        $cuerpo = @{ prefixes = $viejos } | ConvertTo-Json -Compress
        Pedir "DELETE" "/object/versiones" @("-H", "Content-Type: application/json", "-d", $cuerpo) | Out-Null
        Write-Host "Borradas: $($viejos -join ', ')"
    }

    Write-Host ""
    Write-Host "Listo: versión 1.$nueva publicada. Los teléfonos la verán al abrir la app."
    Write-Host "Recuerda hacer commit de app\version.properties."
} finally {
    Remove-Item -Force -ErrorAction SilentlyContinue $cabeceras
}
