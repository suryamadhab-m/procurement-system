# Security (Milestone 4)

The system uses **email + password sign-in** and **JWT tokens**. Every API call except sign-in and a few public pages must carry a valid token, and each action checks the user's role.

## How sign-in works

1. The user sends email + password to `POST /api/auth/login`.
2. The backend checks the password against the **BCrypt hash** in `users.password_hash` (passwords are never stored as plain text).
3. If it matches, the backend returns a **JWT token** valid for **8 hours**, plus the user's details and roles.
4. The frontend sends the token on every call in the header:
   ```
   Authorization: Bearer <token>
   ```
5. `JwtAuthFilter` checks the token's signature and expiry, then loads the user **fresh from the database** on every request. A user deactivated by the admin is locked out at once, even with a valid token.

Wrong email, wrong password and inactive user all return the same answer (`401 "Wrong email or password"`), so nobody can find out which emails exist. Every attempt is written to the audit log (`LOGIN` or `LOGIN_FAILED`).

## 401 vs 403

| Code | Meaning | Example |
|------|---------|---------|
| 401 Unauthorized | Not signed in: no token, forged token or expired token | Calling `/api/requisitions` without a token |
| 403 Forbidden | Signed in, but the role is not allowed | An employee opening the audit log |

Both come back in the usual error format: `{ "success": false, "status": ..., "message": ... }`.

## Public and protected paths

| Path | Access |
|------|--------|
| `POST /api/auth/login` | Public |
| `/api/system/status`, `/actuator/health`, `/actuator/info` | Public |
| Swagger UI and `/v3/api-docs` | Public (calls still need a token) |
| Other `/actuator/**` | ADMIN only |
| Everything else under `/api/**` | Signed-in users; each service then checks the role |

## Roles

| Role | Typical user | Can do |
|------|--------------|--------|
| EMPLOYEE | Rahul, Priya | Raise and track own requisitions |
| MANAGER | Anita, Karan | Approve level 1 for their team |
| PROCUREMENT_OFFICER | Vikram | Approve level 2, manage suppliers and purchase orders |
| FINANCE | Neha | Approve level 3, budgets, reports |
| ADMIN | System Admin | Users, roles, audit log, everything |
| SUPPLIER | Apex, Kalinga, Zenith logins | Supplier portal only: their own orders |

## Main classes

| Class | Job |
|-------|-----|
| `security/JwtService` | Creates and checks tokens (JJWT 0.12, HMAC-SHA key from `JWT_SECRET`) |
| `security/JwtAuthFilter` | Reads the `Authorization` header, sets the signed-in user and roles |
| `config/SecurityConfig` | Public paths, stateless sessions, 401/403 JSON answers, BCrypt encoder |
| `security/CurrentUser` + `CurrentUserArgumentResolver` | `@CurrentUser Long userId` in controllers (replaced the old `X-User-Id` header) |
| `service/AuthService`, `controller/AuthController` | `POST /api/auth/login`, `GET /api/auth/me` |

## Using Swagger

1. Open http://localhost:8080/swagger-ui.html
2. `POST /api/auth/login` → Try it out → `{ "email": "vikram.das@demo.local", "password": "Demo@123" }`
3. Copy the `token` value, click **Authorize 🔒**, paste it, **Authorize**.
4. Every call now sends the token. **Logout** in the same box removes it.

## Demo logins (fake data)

All use the password **Demo@123**.

| Login | Role |
|-------|------|
| rahul.sharma@demo.local | Employee |
| anita.rao@demo.local | Manager |
| vikram.das@demo.local | Procurement Officer |
| neha.gupta@demo.local | Finance |
| admin@demo.local | Admin |
| sales@apexit.demo.local | Supplier (Apex IT Solutions) |
| orders@kalingaoffice.demo.local | Supplier (Kalinga Office Mart) |
| sales@zenith.demo.local | Supplier (Zenith Electronics) |

## Secrets

| Setting | Where it lives | Rule |
|---------|----------------|------|
| `JWT_SECRET` | IntelliJ run configuration, or `.env` for Docker | At least 32 characters. Never committed. |
| `DB_PASSWORD` | Same | Never committed. |
| `application.properties` | Git | Only `${...}` placeholders with dev-only defaults |

If a secret is ever pushed: change it immediately (a new `JWT_SECRET` makes every old token invalid), then remove the file from Git.

## Tests

- '`AuthControllerTest`: right password gives a token; wrong password gives 401; no token or a forged token gives 401.
- All controller tests sign in with real tokens through the `TestTokens` helper (`tokens.bearer(userId)`).
- `Milestone4SchemaTest`: supplier logins exist, are linked to their supplier and have the demo password.

## Optional email OTP

- The frontend supports an optional OTP step when login returns
  `otpRequired: true` and a `challengeId`. It sends the 6-digit code and
  challenge ID to `POST /api/auth/verify-otp`.
- Keep OTP disabled until the backend verification endpoint and email delivery
  flow are available. The current login endpoint continues to issue a JWT
  directly when OTP is disabled.

The backend must enforce the OTP lifetime, attempt limit and resend cooldown;
the screen does not replace those checks.

## Remaining Milestone 4 work

- **Role rules on every controller** (`@PreAuthorize`), so a wrong role is stopped before the service runs.