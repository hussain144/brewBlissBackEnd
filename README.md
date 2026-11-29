# BREW & BLISS Backend

Spring Boot REST API for the BREW & BLISS store. Requires Java 21, Maven, and PostgreSQL.

## PostgreSQL

Run the setup script from the backend directory. It prompts locally for the PostgreSQL administrator password and an optional initial admin password, generates a strong app-user password and JWT secret, and saves local settings to the Git-ignored `.env` file.

```powershell
.\database\setup-postgresql.ps1
```

The script creates the `brewbliss_app` login role and `brew_bliss` database if they do not already exist. Start the API from the backend directory:

```powershell
mvn spring-boot:run
```

The optional admin password is entered during setup; if skipped, no admin account is seeded. No public admin registration is provided.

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
