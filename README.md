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

Hibernate updates the schema on startup. For an existing database, run `database/migrations/003_email_magic_links.sql` once to remove OTP challenge storage and create one-time email link storage. `database/schema.sql` is available for fresh manual schema creation.

## Tests

```powershell
mvn test
```

Tests use an isolated in-memory H2 database and do not require PostgreSQL.

## API

The API listens on port `8080`. Customer and admin authentication endpoints are:

- `POST /api/auth/register` - creates a pending customer and emails a verification link
- `POST /api/auth/login` - customer email/mobile and password login
- `POST /api/auth/login/request-link` - emails a passwordless sign-in link
- `POST /api/auth/email-link/verify` - verifies a link and signs in
- `POST /api/admin/auth/login` - admin username and password login

Product, inventory, order, delivery availability, and outlet endpoints are implemented under `/api`.

Customer registration requires an email address and password; mobile is optional. Customers can sign in with their password or request a one-time email link. Link verification creates an authenticated session. Set SMTP and the frontend URL in the ignored `.env`:

```properties
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=your-sender@gmail.com
SMTP_PASSWORD=your-provider-app-password
FRONTEND_BASE_URL=http://localhost:4200
EMAIL_LINK_EXPIRATION_MINUTES=10
EMAIL_LINK_COOLDOWN_SECONDS=60
```

Email links contain a cryptographically random, single-use token; only its SHA-256 hash is stored. Links expire after 10 minutes and have a 60-second resend cooldown. The verification page asks the user to click a button before consuming the link, to reduce accidental use by email link scanners. SMTP must be configured before email authentication can be used.

Configure production secrets using environment variables; never commit `.env` files or credentials.
