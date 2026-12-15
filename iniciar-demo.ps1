# iniciar-demo.ps1
# Levanta el backend en perfil demo con una clave JWT estable y protegida (DPAPI).
$ErrorActionPreference = 'Stop'

$keyDir = Join-Path $env:LOCALAPPDATA 'CAOS'
$keyFile = Join-Path $keyDir 'jwt-secret.dat'
New-Item -ItemType Directory -Force -Path $keyDir | Out-Null

if (-not (Test-Path $keyFile)) {
    $bytes = New-Object byte[] 32
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $secret = [Convert]::ToBase64String($bytes)
    ($secret | ConvertTo-SecureString -AsPlainText -Force | ConvertFrom-SecureString) |
        Set-Content -Path $keyFile -Encoding ASCII
    Write-Host "Clave JWT creada en $keyFile (protegida para tu usuario de Windows)."
}

$secure = (Get-Content $keyFile -Raw).Trim() | ConvertTo-SecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {
    $env:CAOS_JWT_SECRET = [Runtime.InteropServices.Marshal]::PtrToStringUni($ptr)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
}

if (-not $env:CAOS_DB_URL)  { $env:CAOS_DB_URL  = 'jdbc:postgresql://localhost:5432/caos' }
if (-not $env:CAOS_DB_USER) { $env:CAOS_DB_USER = 'postgres' }
# CAOS_DB_PASSWORD: definirlo antes si tu PostgreSQL local tiene contraseña.

Push-Location $PSScriptRoot
try {
    .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
} finally {
    Pop-Location
}