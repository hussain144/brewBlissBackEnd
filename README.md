# BREW & BLISS Backend

Spring Boot REST API for the BREW & BLISS store. Requires Java 21, Maven, and PostgreSQL.

## PostgreSQL

Run the setup script from the backend directory. It uses the installed PostgreSQL client and prompts locally for the PostgreSQL administrator password and a new application-user password. Do not send either password in chat.

```powershell
.\database\setup-postgresql.ps1
```

The script creates the `brewbliss_app` login role and `brew_bliss` database if they do not already exist. Then start the API with the app user's password and a private JWT secret:

```powershell
$env:DB_HOST="localhost"
$env:DB_PORT="5432"
$env:DB_NAME="brew_bliss"
$env:DB_USERNAME="brewbliss_app"
$secureDbPassword = Read-Host "Application database password" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureDbPassword)
try { $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
$jwtBytes = New-Object byte[] 48
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $rng.GetBytes($jwtBytes)
    $env:JWT_SECRET = [Convert]::ToBase64String($jwtBytes)
} finally {
    $rng.Dispose()
    [Array]::Clear($jwtBytes, 0, $jwtBytes.Length)
}
mvn spring-boot:run
```

The admin account `admin@brewbliss.com` is created only when `SEED_ADMIN_PASSWORD` is set. No public admin registration is provided. If that variable is unset, no seeded admin account is created.

Hibernate updates the schema on startup. `database/schema.sql` is available for manual schema creation if desired.

## Tests

```powershell
mvn test
```

Tests use an isolated in-memory H2 database and do not require PostgreSQL.

## API

The API listens on port `8080`. Customer and admin authentication endpoints are:

- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/admin/auth/login`

Product, inventory, order, delivery availability, and outlet endpoints are implemented under `/api`.

Configure production secrets using environment variables; never commit `.env` files or credentials.
