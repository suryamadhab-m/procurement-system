# Frontend authentication

The sign-in page uses `POST /api/auth/login` with an email and password. When
OTP is enabled, the response contains `otpRequired`, `challengeId`,
`maskedEmail`, and `expiresInSeconds`; the frontend shows the code screen and
posts `{ "challengeId": "...", "code": "123456" }` to
`POST /api/auth/verify-otp`. With OTP disabled, login returns a JWT directly.

The OTP screen displays the expiry countdown, disables verification after the
code expires, and enables resend after 30 seconds. Resend posts
`{ "challengeId": "..." }` to `POST /api/auth/resend-otp`; the server remains
the authority for expiry, attempt limits and cooldowns.

Forgot password is available at `/forgot-password`:

1. Enter an email; the page posts it to `POST /api/auth/forgot-password`.
   The response is intentionally identical for known and unknown accounts.
2. Enter the emailed six-digit code and a new password; the page posts
   `{ "email": "...", "code": "...", "newPassword": "..." }` to
   `POST /api/auth/reset-password`.

The API client stores successful JWTs in local storage and sends them as
`Authorization: Bearer <token>` on subsequent requests. A 401 from a protected
request clears the token and returns the browser to sign-in. OTP is controlled
by `OTP_ENABLED`; for the Mailpit demo, keep the backend mail service running
and check http://localhost:8025 for codes.
