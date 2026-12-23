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
    $revisar = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))
    # En Supabase hay que tocar el ojo antes de copiar; si no, se copia cortada.
    if (-not $revisar.StartsWith("sb_secret_") -or $revisar.Length -lt 30) {
        throw "Esa no es la clave secreta completa. En Supabase toca el ojo para verla entera, cópiala y vuelve a correr el script."
    }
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
# Las claves nuevas de Supabase (sb_secret_) van solo en "apikey": no son JWT.
Set-Content -Encoding ascii $cabeceras "apikey: $clave"

# Windows PowerShell les quita las comillas a los argumentos de curl: el JSON siempre va en un archivo.
$cuerpoJson = Join-Path $env:TEMP ("empenos-cuerpo-" + [guid]::NewGuid() + ".json")
function Pedir([string]$metodo, [string]$ruta, [string[]]$extra, [string]$json = "") {
    if ($json) {
        [IO.File]::WriteAllText($cuerpoJson, $json, (New-Object Text.UTF8Encoding $false))
        $extra = @("-H", "Content-Type: application/json", "--data-binary", "@$cuerpoJson") + $extra
    }
    $salida = & curl.exe -s -w "`n%{http_code}" -X $metodo -H "@$cabeceras" @extra "$almacen$ruta"
    $lineas = @($salida)
    return @{ codigo = [int]$lineas[-1]; texto = ($lineas[0..($lineas.Count - 2)] -join "`n") }
}

$publicado = $false
try {
    # --- Número de versión ---
    $archivoVersion = Join-Path $raiz "app\version.properties"
    $textoVersion = Get-Content $archivoVersion -Raw
    $anterior = [int]([regex]::Match($textoVersion, "versionCode=(\d+)").Groups[1].Value)
    $nueva = $anterior + 1
    # 9 es "1.9", 10 es "2.0", 11 es "2.1"... El mismo cálculo está en app\build.gradle.kts.
    $nombreVersion = "$(1 + [math]::Floor($nueva / 10)).$($nueva % 10)"
    Set-Content -Encoding ascii -NoNewline -Path $archivoVersion -Value ($textoVersion -replace "versionCode=\d+", "versionCode=$nueva")
    Write-Host "Versión $anterior -> $nueva"

    # --- APK comprimido ---
    & .\gradlew.bat assembleRelease -q
    if ($LASTEXITCODE -ne 0) {
        Set-Content -Encoding ascii -NoNewline -Path $archivoVersion -Value $textoVersion
        throw "No se pudo armar el APK. La versión vuelve a $anterior."
    }
    $apk = Join-Path $raiz "app\build\outputs\apk\release\app-release.apk"
    $tamano = (Get-Item $apk).Length
    if ($tamano -gt 50MB) { throw "El APK pesa más de 50 MB y Supabase gratis no lo acepta." }
    $sha = (Get-FileHash -Algorithm SHA256 $apk).Hash.ToLower()
    $nombre = "empenos-$nueva.apk"

    # --- Balde privado (si ya existe, Supabase responde 400 o 409 y se sigue) ---
    $r = Pedir "POST" "/bucket" @() '{"id":"versiones","name":"versiones","public":false}'
    if ($r.codigo -ge 300 -and $r.texto -notmatch "already exists|Duplicate") { throw "No se pudo crear el balde: $($r.codigo) $($r.texto)" }

    Write-Host "Subiendo $nombre ($([math]::Round($tamano / 1MB, 1)) MB)..."
    $r = Pedir "POST" "/object/versiones/$nombre" @("-H", "Content-Type: application/vnd.android.package-archive", "-H", "x-upsert: true", "--data-binary", "@$apk")
    if ($r.codigo -ge 300) { throw "No se pudo subir el APK: $($r.codigo) $($r.texto)" }

    if (-not $Notas) { $Notas = (git log -1 --format=%s) -replace "^(feat|fix|chore|refactor):\s*", "" }
    $json = [ordered]@{
        versionCode = $nueva
        versionName = $nombreVersion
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
    $r = Pedir "POST" "/object/list/versiones" @() '{"prefix":"","limit":100}'
    $viejos = @(($r.texto | ConvertFrom-Json) | ForEach-Object { $_.name } |
        Where-Object { $_ -match "^empenos-(\d+)\.apk$" -and [int]$Matches[1] -lt ($nueva - 1) })
    if ($viejos.Count -gt 0) {
        $cuerpo = @{ prefixes = $viejos } | ConvertTo-Json -Compress
        Pedir "DELETE" "/object/versiones" @() $cuerpo | Out-Null
        Write-Host "Borradas: $($viejos -join ', ')"
    }

    $publicado = $true
    Write-Host ""
    Write-Host "Listo: versión $nombreVersion publicada. Los teléfonos la verán al abrir la app."
    Write-Host "Recuerda hacer commit de app\version.properties."
} finally {
    Remove-Item -Force -ErrorAction SilentlyContinue $cabeceras, $cuerpoJson
    # Si algo falló antes de publicar, el número de versión vuelve a como estaba.
    if (-not $publicado -and $textoVersion) {
        Set-Content -Encoding ascii -NoNewline -Path $archivoVersion -Value $textoVersion
        Write-Host "No se publicó nada. La versión sigue en $anterior."
    }
}
