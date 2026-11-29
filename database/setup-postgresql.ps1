$ErrorActionPreference = 'Stop'

$psql = 'C:\Program Files\PostgreSQL\19\bin\psql.exe'
if (-not (Test-Path $psql)) {
    $command = Get-Command psql.exe -ErrorAction SilentlyContinue
    if ($command) {
        $psql = $command.Source
    } else {
        throw 'psql.exe was not found. Install PostgreSQL command-line tools or update the path in this script.'
    }
}

$sqlFile = Join-Path $PSScriptRoot 'setup-postgresql.sql'
& $psql -h localhost -p 5432 -U postgres -d postgres -W -v ON_ERROR_STOP=1 -f $sqlFile
if ($LASTEXITCODE -ne 0) {
    throw "PostgreSQL setup failed with exit code $LASTEXITCODE."
}

Write-Output 'PostgreSQL role and database setup completed.'
