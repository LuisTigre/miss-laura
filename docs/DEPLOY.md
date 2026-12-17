# Deploy

Frontend and backend run on one VPS. The database stays on Supabase.

```
Browser -> Caddy (HTTPS) -> /api/*  -> backend (Spring Boot) -> Supabase
                         -> the rest -> frontend (nginx)
```

A merge to `main` runs CI. When CI passes, the `Deploy` workflow builds both Docker images, sends the
release to the VPS and waits until the backend is healthy. If it is not, the previous release is
started again. The app is down for a short time while the backend restarts.

## First setup

### 1. Prepare the VPS

Connect as root and run:

```bash
curl -fsSL https://raw.githubusercontent.com/LuisTigre/miss-laura/main/deploy/setup-vps.sh -o setup-vps.sh
bash setup-vps.sh
```

It installs Docker, turns on the firewall (SSH, HTTP, HTTPS), security updates and fail2ban, creates
the `deploy` user, and prints the values for the next step.

### 2. Add the settings in GitHub

Repository > Settings > Secrets and variables > Actions.

| Secret | Value |
| :--- | :--- |
| `VPS_HOST` | Printed by the script |
| `VPS_KNOWN_HOSTS` | Printed by the script |
| `VPS_SSH_KEY` | Printed by the script |
| `BACKEND_ENV` | The whole backend `.env` file, see below |

| Variable | Value |
| :--- | :--- |
| `APP_DOMAIN` | Address without `https://`. Printed by the script until there is a domain |
| `SUPABASE_URL` | `https://PROJECT_REF.supabase.co` |
| `SUPABASE_ANON_KEY` | The public anon key. Never the `service_role` key |
| `DEPLOY_ENABLED` | `true`. Add it last: nothing is deployed before it is set |

`BACKEND_ENV` needs at least these lines. Write values without quotes:

```
DATABASE_URL=postgresql://postgres.PROJECT_REF:PASSWORD@aws-0-eu-central-1.pooler.supabase.com:5432/postgres
SUPABASE_URL=https://PROJECT_REF.supabase.co
```

Special characters in the database password must be percent-encoded (`@` is `%40`, `#` is `%23`).
The optional keys are in `apps/backend/.env.example`. `PUBLIC_URL`, `CORS_ORIGINS` and
`SWAGGER_ENABLED` are set by the deploy.

### 3. Allow the address in Supabase

Authentication > URL Configuration: set the Site URL to `https://APP_DOMAIN` and add
`https://APP_DOMAIN/**` to the redirect URLs.

### 4. Deploy

Actions > Deploy > Run workflow, on `main`. A manual run does not wait for CI.

## Temporary address

`misslaura.<ip-with-dashes>.sslip.io` points to the VPS without a domain. It is a free third-party
service: use it for testing, and do not share it with clients.

## Moving to a real domain

1. Create an `A` record that points to the VPS.
2. Change the `APP_DOMAIN` variable and run the Deploy workflow. The certificate is automatic.
3. Update the addresses in Supabase (step 3 above) and, if used, the Stripe webhook.

## Emails

Without `RESEND_API_KEY` the app works and messages are marked "Not sent". To turn them on later,
verify the domain in Resend, add `RESEND_API_KEY`, `MAIL_FROM` and `OWNER_EMAIL` to `BACKEND_ENV`,
and run the Deploy workflow.

## Going back to an older version

Revert the change on `main`; the revert is deployed like any other change. Database migrations are not
undone by a rollback, so a migration must keep working with the previous version of the backend.

## Looking at the server

```bash
cd /opt/misslaura/current
docker compose --env-file release.env ps
docker compose --env-file release.env logs --tail 100 misslaura-backend
```
