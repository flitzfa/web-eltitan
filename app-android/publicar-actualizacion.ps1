# Publica una versión nueva de El Titán Admin para que la app se actualice sola.
# Uso:  .\publicar-actualizacion.ps1 -Notas "Qué cambió en esta versión"
# Requiere: gh (logueado) y compilar en esta PC, porque la firma sale de ~/.android/debug.keystore.
param(
    [Parameter(Mandatory)][string]$Notas,
    [switch]$SinSubirVersion
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

if (-not $env:JAVA_HOME -or -not (Test-Path $env:JAVA_HOME)) {
    $jdk = "C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot"
    if (Test-Path $jdk) { $env:JAVA_HOME = $jdk }
}

$repo = 'flitzfa/web-eltitan'
$gradle = Join-Path $PSScriptRoot 'app\build.gradle.kts'
$utf8 = New-Object System.Text.UTF8Encoding($false)
$original = [IO.File]::ReadAllText($gradle)

$currentCode = [int][regex]::Match($original, 'versionCode = (\d+)').Groups[1].Value
if ($SinSubirVersion) {
    $code = $currentCode
    $name = [regex]::Match($original, 'versionName = "([^"]*)"').Groups[1].Value
} else {
    # Sube el versionCode en 1: la app solo ofrece la actualización si el número es mayor al instalado
    $code = $currentCode + 1
    $name = "1.$($code - 1)"
    $updated = $original -replace 'versionCode = \d+', "versionCode = $code" -replace 'versionName = "[^"]*"', "versionName = `"$name`""
    [IO.File]::WriteAllText($gradle, $updated, $utf8)
}

& .\gradlew.bat assembleRelease --console=plain -q
if ($LASTEXITCODE -ne 0) {
    if (-not $SinSubirVersion) { [IO.File]::WriteAllText($gradle, $original, $utf8) }
    throw 'Falló la compilación; no se publicó nada y el versionCode quedó como estaba.'
}

$tag = "v$name"
$out = Join-Path $env:TEMP "eltitan-release-$tag"
New-Item -ItemType Directory -Force $out | Out-Null
$apk = Join-Path $out 'ElTitan-Admin.apk'
$json = Join-Path $out 'version.json'
Copy-Item 'app\build\outputs\apk\release\app-release.apk' $apk -Force
Copy-Item $apk (Join-Path $PSScriptRoot 'ElTitan-Admin.apk') -Force

$manifest = [ordered]@{
    versionCode = $code
    versionName = $name
    notes = $Notas
    apkUrl = "https://github.com/$repo/releases/download/$tag/ElTitan-Admin.apk"
} | ConvertTo-Json
[IO.File]::WriteAllText($json, $manifest, $utf8)

gh release create $tag $apk $json --repo $repo --title "El Titán Admin v$name" --notes $Notas --latest
if ($LASTEXITCODE -ne 0) { throw 'La compilación anduvo pero falló la subida a GitHub.' }
Write-Host "Listo: versión $name (versionCode $code) publicada en $repo. La app la va a ofrecer la próxima vez que se abra." -ForegroundColor Green
