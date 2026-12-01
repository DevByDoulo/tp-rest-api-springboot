# Charge les variables d'un fichier .env dans la session PowerShell COURANTE.
# Spring Boot ne lit pas .env : il lit les variables d'environnement du processus.
# Usage (noter le point + espace, pour exécuter dans la session courante) :
#   . .\scripts\load-env.ps1            # lit .\.env
#   . .\scripts\load-env.ps1 -Path autre.env
param([string]$Path = ".env")

if (-not (Test-Path $Path)) {
    Write-Error "Fichier $Path introuvable. Copiez .env.example en .env et remplacez les marqueurs."
    return
}

$count = 0
foreach ($line in Get-Content -Path $Path -Encoding UTF8) {
    $trimmed = $line.Trim()
    if ($trimmed -eq "" -or $trimmed.StartsWith("#")) { continue }
    $index = $trimmed.IndexOf("=")
    if ($index -lt 1) { continue }
    $name = $trimmed.Substring(0, $index).Trim()
    $value = $trimmed.Substring($index + 1).Trim().Trim('"')
    if ($value -match '^<.*>$') {
        Write-Warning "$name contient encore un marqueur ($value) : remplacez-le dans $Path."
    }
    Set-Item -Path "Env:$name" -Value $value
    $count++
}
# Les valeurs ne sont jamais affichées
Write-Host "$count variables chargées depuis $Path (valeurs masquées)."
