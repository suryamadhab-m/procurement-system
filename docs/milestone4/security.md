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
| `POST /api/auth/login`, `POST /api/auth/verify-otp`, `POST /api/auth/resend-otp`, `POST /api/auth/forgot-password`, `POST /api/auth/reset-password` | Public |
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

- `AuthControllerTest`: correct password gives a token when OTP is disabled; wrong password gives 401; missing or forged tokens give 401.
- `AuthOtpIntegrationTest`: verifies the complete email OTP flow:
  - Correct password starts OTP verification and returns a challenge ID without a JWT.
  - Correct OTP returns a JWT and allows access to `/api/auth/me`.
  - Wrong OTP returns 401 and increments the failed-attempt count.
  - Five incorrect attempts prevent further verification.
  - Expired OTPs are rejected.
  - An OTP cannot be reused.
  - Resending within 30 seconds is rejected.
  - Forgot password for an unknown email returns a generic success response without sending an email.
  - Correct password-reset OTP changes the password; the old password stops working and the new password works.
- `SecurityIntegrationTest`: verifies missing tokens, tampered tokens and role-based access restrictions.
- `Milestone4SchemaTest`: verifies supplier logins, supplier links and demo passwords.
- All other controller tests use the existing test authentication setup where applicable.

## Email OTP authentication

OTP is enabled through the `app.otp.enabled` configuration property.

When OTP is enabled:

1. The user submits email and password to `POST /api/auth/login`.
2. After successful password verification, the backend generates a six-digit OTP.
3. The OTP is emailed to the registered user.
4. The backend returns `otpRequired`, `challengeId` and a masked email address. It does not return a JWT at this stage.
5. The user submits the challenge ID and OTP to `POST /api/auth/verify-otp`.
6. After successful verification, the backend returns a JWT and user details.

### OTP security rules

- OTP codes are stored as BCrypt hashes, not plain-text codes.
- OTP expires after 5 minutes.
- A maximum of 5 incorrect attempts is allowed.
- Resending is restricted by a 30-second cooldown.
- A successfully used OTP cannot be reused.
- Expired and used OTPs are rejected.

### Password reset

- `POST /api/auth/forgot-password` starts the password-reset OTP flow.
- Unknown email addresses receive the same generic success response to prevent account enumeration.
- `POST /api/auth/reset-password` verifies the OTP and updates the password hash.

### Configuration

| Property | Default |
|---|---:|
| `app.otp.enabled` | `true` |
| `app.otp.expiry-minutes` | `5` |
| `app.otp.max-attempts` | `5` |
| `app.otp.resend-seconds` | `30` |

For automated tests, OTP is disabled in the general test profile. `AuthOtpIntegrationTest` explicitly enables it using `@TestPropertySource`.

When OTP is disabled, successful password authentication returns a JWT directly.


## Remaining Milestone 4 work

- **Role rules on every controller** (`@PreAuthorize`), so a wrong role is stopped before the service runs.