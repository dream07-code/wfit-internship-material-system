param(
    [string]$MysqlHost = $(if ($env:MYSQL_HOST) { $env:MYSQL_HOST } else { 'localhost' }),
    [int]$MysqlPort = $(if ($env:MYSQL_PORT) { [int]$env:MYSQL_PORT } else { 3306 }),
    [string]$MysqlDatabase = $(if ($env:MYSQL_DATABASE) { $env:MYSQL_DATABASE } else { 'internship' }),
    [string]$MysqlUser = $(if ($env:MYSQL_USER) { $env:MYSQL_USER } else { 'internship' }),
    [string]$MysqlPassword = $(if ($env:MYSQL_PASSWORD) { $env:MYSQL_PASSWORD } else { 'internship' })
)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$composeFile = Join-Path $repoRoot 'deploy\docker-compose.yml'
$envFile = Join-Path $repoRoot 'deploy\.env.example'
$sqlFile = Join-Path $PSScriptRoot 'seed-demo.sql'
$sql = Get-Content -LiteralPath $sqlFile -Raw

$docker = Get-Command docker -ErrorAction SilentlyContinue
if ($docker) {
    $sql | & docker compose --env-file $envFile -f $composeFile exec -T mysql mysql `
        --user=$MysqlUser --password=$MysqlPassword $MysqlDatabase
    if ($LASTEXITCODE -ne 0) {
        throw 'Demo seed SQL failed through Docker Compose.'
    }
} else {
    $mysql = Get-Command mysql -ErrorAction SilentlyContinue
    if (-not $mysql) {
        throw 'Neither docker nor mysql client is available. Start MySQL manually and run scripts/seed-demo.sql.'
    }
    $sql | & mysql -h $MysqlHost -P $MysqlPort -u $MysqlUser "-p$MysqlPassword" $MysqlDatabase
    if ($LASTEXITCODE -ne 0) {
        throw 'Demo seed SQL failed.'
    }
}

Write-Host 'Demo data reset complete.'
Write-Host 'Restart the backend with SPRING_PROFILES_ACTIVE=demo to recreate demo users and the sample submission.'
