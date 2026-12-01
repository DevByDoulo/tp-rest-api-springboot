# Génère une clé JWT aléatoire de 32 octets (256 bits), encodée en Base64,
# et vérifie sa taille après décodage. À copier dans JWT_SECRET_BASE64 du fichier .env local.
# Usage : .\scripts\generate-jwt-secret.ps1
param([int]$Bytes = 32)

if ($Bytes -lt 32) { throw "HS256 exige au moins 32 octets." }
$buffer = New-Object byte[] $Bytes
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($buffer)
$rng.Dispose()
$key = [Convert]::ToBase64String($buffer)

$decoded = [Convert]::FromBase64String($key).Length
if ($decoded -lt 32) { throw "Clé trop courte : $decoded octets" }
Write-Host "Taille après décodage : $decoded octets (OK)"
Write-Output $key
