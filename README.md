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

Hibernate updates the schema on startup. For an existing database, run `database/migrations/002_customer_otp.sql` once to allow phone-only accounts and create OTP storage. `database/schema.sql` is available for fresh manual schema creation.

## Tests

```powershell
mvn test
```

Tests use an isolated in-memory H2 database and do not require PostgreSQL.

## API

The API listens on port `8080`. Customer and admin authentication endpoints are:

- `POST /api/auth/register` - requests an email or WhatsApp verification code
- `POST /api/auth/register/verify-otp` - completes customer registration
- `POST /api/auth/login` - customer email/mobile and password login
- `POST /api/auth/login/request-otp` and `/api/auth/login/verify-otp` - passwordless customer login
- `POST /api/admin/auth/login` - admin username and password login

Product, inventory, order, delivery availability, and outlet endpoints are implemented under `/api`.

Customer registration accepts email, mobile, or both. If an email is provided, the OTP is sent by email; otherwise phone OTPs are sent by WhatsApp. Phone numbers must use international format (10-digit Indian numbers are normalized to `+91`). Email OTP uses SMTP. WhatsApp OTP uses a Twilio WhatsApp sender and an approved Content Template. Create a template with placeholders `{{1}}` (code) and `{{2}}` (expiry in minutes), then set its Content SID and sender below:

```properties
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=your-sender@gmail.com
SMTP_PASSWORD=your-provider-app-password
TWILIO_ACCOUNT_SID=your-account-sid
TWILIO_AUTH_TOKEN=your-auth-token
TWILIO_WHATSAPP_FROM=whatsapp:+14155238886
TWILIO_WHATSAPP_CONTENT_SID=HX...
```

The sender above is Twilio's WhatsApp Sandbox example; recipients must join the sandbox. For production, use an approved WhatsApp sender and an approved authentication template. Email and Twilio credentials are not committed. OTPs expire after 10 minutes, are stored hashed, allow five attempts, and have a 60-second resend cooldown. OTP requests return a service-unavailable error until the selected notification channel is configured.

Configure production secrets using environment variables; never commit `.env` files or credentials.
