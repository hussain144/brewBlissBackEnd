DO $setup$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'brewbliss_app') THEN
        CREATE ROLE brewbliss_app LOGIN;
    END IF;
END
$setup$;

\password brewbliss_app

SELECT 'CREATE DATABASE brew_bliss OWNER brewbliss_app'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'brew_bliss')
\gexec
