# Crée le rôle tp_api et les bases tp_rest / tp_rest_test avec un compte d'ADMINISTRATION PostgreSQL.
# Le mot de passe de tp_api est lu dans DB_PASSWORD (fichier .env) ; celui de l'admin est demandé par psql.
# Usage : .\scripts\create-database.ps1 -Port 5432 -AdminUser postgres [-Psql "C:\Program Files\PostgreSQL\16\bin\psql.exe"]
param(
    [string]$DbHost = "localhost",
    [int]$Port = 5432,
    [string]$AdminUser = "postgres",
    [string]$Psql = "psql",
    [string]$EnvFile = ".env"
)

. "$PSScriptRoot\load-env.ps1" -Path $EnvFile
if (-not $env:DB_PASSWORD) { throw "DB_PASSWORD absent : renseignez-le dans $EnvFile." }

& $Psql -h $DbHost -p $Port -U $AdminUser -d postgres `
    -v "api_password=$env:DB_PASSWORD" `
    -f "$PSScriptRoot\..\sql\01-create-database-and-role.sql"
