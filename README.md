# BREW & BLISS Backend

Spring Boot REST API for the BREW & BLISS store. Requires Java 21, Maven, and PostgreSQL.

## PostgreSQL

Create a database:

```powershell
createdb -U postgres brew_bliss
```

Set environment variables in PowerShell before starting the API:

```powershell
$env:DB_HOST="localhost"
$env:DB_PORT="5432"
$env:DB_NAME="brew_bliss"
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="your-postgres-password"
$env:JWT_SECRET="replace-with-a-random-secret-at-least-32-bytes-long"
$env:SEED_ADMIN_PASSWORD="set-a-unique-admin-password"
mvn spring-boot:run
```

The admin account `admin@brewbliss.com` is created only when `SEED_ADMIN_PASSWORD` is set. No public admin registration is provided. If that variable is unset, no seeded admin account is created.

Apply the SQL in `database/schema.sql` from the repository root if you want to create tables manually. Otherwise, Hibernate updates the schema on startup.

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
