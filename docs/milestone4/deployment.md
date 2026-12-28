# Deployment with Docker (Milestone 4)

One command starts the whole system: MySQL, a test mail inbox (Mailpit), the Spring Boot backend and the React frontend.

## What runs where

| Service  | Image                         | Address                         |
|----------|-------------------------------|---------------------------------|
| db       | mysql:8.4                     | inside Docker only (host `db`)  |
| mailpit  | axllent/mailpit               | http://localhost:8025           |
| backend  | built from `Dockerfile`       | http://localhost:8080           |
| frontend | built from `frontend/Dockerfile` (nginx) | http://localhost:3000 |

## First run

1. Install Docker Desktop and make sure it shows **Engine running**.
2. In the project folder, create your own `.env` from the example and fill in both values:
   ```
   copy .env.example .env
   ```
   - `DB_PASSWORD`: any password for the MySQL inside Docker
   - `JWT_SECRET`: at least 32 letters and digits
3. Free the ports: stop the app in IntelliJ, stop `npm run dev`, and run `docker stop mailpit` if you started Mailpit separately.
4. Start everything:
   ```
   docker compose up --build
   ```
   The first build takes 5–10 minutes. It is ready when the log shows `Started ProcurementApplication`.

## Check that it works

- http://localhost:8080/api/system/status → `"tablesPresent": "22/22"`
- http://localhost:8080/swagger-ui.html → `POST /api/auth/login` with `vikram.das@demo.local` / `Demo@123` → 200
- http://localhost:3000 → the React app
- http://localhost:8025 → the Mailpit inbox (all app emails land here)
- OTP is enabled by default; open Mailpit to retrieve sign-in and password-reset codes.
- Sign in as a supplier demo account to open its supplier-only orders and catalog portal.

## Everyday commands

| Task | Command |
|------|---------|
| Start (after the first build) | `docker compose up` |
| Rebuild after code changes | `docker compose up --build` |
| Stop | `Ctrl + C`, then `docker compose down` |
| Stop and wipe the database | `docker compose down -v` |
| Backend log only | `docker compose logs -f backend` |

## Configuration

| Variable | Set in | Meaning |
|----------|--------|---------|
| `DB_PASSWORD` | `.env` | Root password of the Docker MySQL |
| `JWT_SECRET` | `.env` | Key that signs login tokens (32+ characters) |
| `DB_HOST` | compose | `db` inside Docker, `localhost` in IntelliJ |
| `SPRING_PROFILES_ACTIVE` | compose | `prod`: no SQL logging, gzip responses |
| `CORS_ORIGINS` | compose | Where the frontend runs (`http://localhost:3000`) |
| `MAIL_HOST` / `MAIL_PORT` | compose | `mailpit` / `1025` |
| `VITE_API_URL` | compose (build arg) | Backend address used by the frontend build |

## Security

- `.env` holds real values and is listed in `.gitignore`. **Never commit it.** Only `.env.example` (no real values) is in Git.
- All demo data is fake (`@demo.local` emails, password `Demo@123`).

## Troubleshooting

| Problem | Fix |
|---------|-----|
| `port is already allocated` | Something already uses 8080, 3000 or 8025: stop the IntelliJ app, `npm run dev` or `docker stop mailpit` |
| Backend keeps restarting / `Access denied` | `DB_PASSWORD` changed after the first run. Run `docker compose down -v` and start again |
| `WeakKeyException` | `JWT_SECRET` is shorter than 32 characters |
| Frontend returns to sign-in | Sign in again; protected requests need a valid JWT |