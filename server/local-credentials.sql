-- Apply once to the existing PostgreSQL database before enabling password sign-in.
CREATE TABLE IF NOT EXISTS users.password_credentials (
    user_id uuid PRIMARY KEY REFERENCES users.accounts(id) ON DELETE CASCADE,
    login_email varchar(320) NOT NULL UNIQUE CHECK (login_email = lower(trim(login_email))),
    password_hash text NOT NULL
);
