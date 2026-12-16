# Abre DeepAI Code con el puente activado (puerto 9223, solo accesible desde esta PC)
$exe = "$env:LOCALAPPDATA\Programs\deepai-code-desktop\DeepAI Code.exe"

try {
    Invoke-RestMethod "http://127.0.0.1:9223/json/version" -TimeoutSec 2 | Out-Null
    Write-Host "DeepAI Code ya esta abierta con el puente activado. Todo listo." -ForegroundColor Green
    exit 0
} catch {}

if (Get-Process -Name "DeepAI Code" -ErrorAction SilentlyContinue) {
    Write-Host "DeepAI Code esta abierta pero SIN el puente." -ForegroundColor Yellow
    Write-Host "Cerrala del todo (tambien desde el icono al lado del reloj) y volve a correr este script."
    exit 1
}

if (-not (Test-Path $exe)) {
    Write-Host "No encontre DeepAI Code en: $exe" -ForegroundColor Red
    Write-Host "Edita la primera linea de este script con la ruta correcta."
    exit 1
}

Start-Process -FilePath $exe -ArgumentList "--remote-debugging-port=9223"
Write-Host "Abriendo DeepAI Code con el puente..." -ForegroundColor Cyan
for ($i = 0; $i -lt 30; $i++) {
    Start-Sleep -Seconds 1
    try {
        Invoke-RestMethod "http://127.0.0.1:9223/json/version" -TimeoutSec 2 | Out-Null
        Write-Host "Listo: puente activo en el puerto 9223." -ForegroundColor Green
        exit 0
    } catch {}
}
Write-Host "La app abrio pero el puente no respondio. Proba cerrarla y correr de nuevo." -ForegroundColor Red
exit 1
