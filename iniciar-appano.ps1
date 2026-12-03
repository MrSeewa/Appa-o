# Script de arranque completo para Yo Appano (usuario + evento + frontend)
$ErrorActionPreference = "Stop"
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
$enie = [char]0x00F1
$carpetaBack = "Appa${enie}o-back"
$carpetaFront = "Appa${enie}o-front"
$archivoEnv = Join-Path $raiz ".env.local"

if (Test-Path $archivoEnv) {
    Write-Host "Cargando variables de entorno desde .env.local..."
    Get-Content $archivoEnv | ForEach-Object {
        $linea = $_.Trim()
        if ($linea -and -not $linea.StartsWith("#") -and $linea.Contains("=")) {
            $partes = $linea.Split("=", 2)
            $clave = $partes[0].Trim()
            $valor = $partes[1].Trim().Trim('"').Trim("'")
            [System.Environment]::SetEnvironmentVariable($clave, $valor, "Process")
        }
    }
} else {
    Write-Host "Aviso: No se encontro .env.local. Copia .env.example como .env.local si deseas activar el envio real de correos."
}

$rutaUsuario = Join-Path $raiz "$carpetaBack\usuario"
$rutaEvento = Join-Path $raiz "$carpetaBack\evento"
$rutaFront = Join-Path $raiz $carpetaFront

Write-Host "Iniciando microservicio usuario (puerto 8080)..."
Start-Process powershell -WorkingDirectory $rutaUsuario -ArgumentList "-NoExit", "-Command", ".\mvnw.cmd spring-boot:run"

Write-Host "Iniciando microservicio evento (puerto 8081)..."
Start-Process powershell -WorkingDirectory $rutaEvento -ArgumentList "-NoExit", "-Command", ".\mvnw.cmd spring-boot:run"

Write-Host "Iniciando frontend React (puerto 5173)..."
Start-Process powershell -WorkingDirectory $rutaFront -ArgumentList "-NoExit", "-Command", "npm run dev"

Write-Host "Todos los servicios han sido lanzados."
