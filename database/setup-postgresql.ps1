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

function New-RandomSecret {
    $bytes = New-Object byte[] 48
    $generator = [Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $generator.GetBytes($bytes)
        return [Convert]::ToBase64String($bytes)
    } finally {
        $generator.Dispose()
        [Array]::Clear($bytes, 0, $bytes.Length)
    }
}

$adminPassword = Read-Host 'PostgreSQL administrator password' -AsSecureString
$adminPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($adminPassword)
$appPassword = New-RandomSecret
$jwtSecret = New-RandomSecret
$adminEmail = Read-Host 'Initial admin username/email (default admin@brewbliss.com)'
if ([string]::IsNullOrWhiteSpace($adminEmail)) {
    $adminEmail = 'admin@brewbliss.com'
}
$adminSeedSecure = Read-Host 'Initial admin password (leave blank to skip admin account)' -AsSecureString
$adminSeedPassword = ''
$sqlFile = Join-Path $env:TEMP ("brew-bliss-setup-{0}.sql" -f [Guid]::NewGuid().ToString('N'))
$envFile = Join-Path (Split-Path $PSScriptRoot -Parent) '.env'
$completed = $false

try {
    $env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($adminPointer)

    if ($adminSeedSecure.Length -gt 0) {
        $adminSeedPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($adminSeedSecure)
        try {
            $adminSeedPassword = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($adminSeedPointer)
        } finally {
            [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($adminSeedPointer)
        }
    }

    $sql = @'
DO $setup$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'brewbliss_app') THEN
        CREATE ROLE brewbliss_app LOGIN;
    END IF;
END
$setup$;
ALTER ROLE brewbliss_app WITH LOGIN PASSWORD '__APP_PASSWORD__';
SELECT 'CREATE DATABASE brew_bliss OWNER brewbliss_app'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'brew_bliss')
\gexec
'@
    $sql = $sql.Replace('__APP_PASSWORD__', $appPassword)
    Set-Content -Path $sqlFile -Value $sql -Encoding Ascii

    & $psql -w -h localhost -p 5432 -U postgres -d postgres -v ON_ERROR_STOP=1 -f $sqlFile
    if ($LASTEXITCODE -ne 0) {
        throw "PostgreSQL setup failed with exit code $LASTEXITCODE."
    }

    $settings = @(
        'DB_HOST=localhost'
        'DB_PORT=5432'
        'DB_NAME=brew_bliss'
        'DB_USERNAME=brewbliss_app'
        "DB_PASSWORD=$appPassword"
        "JWT_SECRET=$jwtSecret"
        "SEED_ADMIN_EMAIL=$adminEmail"
        "SEED_ADMIN_PASSWORD=$adminSeedPassword"
        'SMTP_HOST='
        'SMTP_PORT=587'
        'SMTP_USERNAME='
        'SMTP_PASSWORD='
        'FRONTEND_BASE_URL=http://localhost:4200'
        'EMAIL_LINK_EXPIRATION_MINUTES=10'
        'EMAIL_LINK_COOLDOWN_SECONDS=60'
    )
    Set-Content -Path $envFile -Value $settings -Encoding Ascii
    $completed = $true
} finally {
    Remove-Item Env:\PGPASSWORD -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($adminPointer)
    Remove-Item $sqlFile -Force -ErrorAction SilentlyContinue
    $adminSeedPassword = $null
    $appPassword = $null
    $jwtSecret = $null
}

if ($completed) {
    Write-Output 'PostgreSQL database and application role are ready.'
    Write-Output 'Local credentials were saved to backend\.env (ignored by Git).'
    if ($adminSeedSecure.Length -gt 0) {
        Write-Output 'The initial admin account was configured as admin@brewbliss.com.'
    } else {
        Write-Output 'No admin account was seeded. Set SEED_ADMIN_PASSWORD before first startup to create one.'
    }
}
