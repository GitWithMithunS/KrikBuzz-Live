# Manual ADMIN provisioning

Signup creates FAN users only. There is no public endpoint for creating an ADMIN. After the V1 user migration has run, an operator can insert the first ADMIN directly in MySQL.

1. Generate a BCrypt password hash locally using `BCryptPasswordEncoder` from Spring Security. Do not use a plain password in SQL or put it in a command line, source file, or log.
2. Connect to the `krickbuzz` database with an authorized MySQL account and run the following SQL, replacing the email, display name and hash placeholders. Use a normalized lowercase email.

```sql
INSERT INTO users (id, email, password_hash, display_name, role)
VALUES (UUID_TO_BIN(UUID()), 'admin@example.com', '<BCrypt hash>', 'Administrator', 'ADMIN');
```

3. Log in through `POST /api/auth/login` and verify that the returned user role is `ADMIN`. Keep the resulting bearer token private.

Do not create an ADMIN until the operator has chosen a real account address and generated the hash. Existing FAN accounts are never promoted by signup.
