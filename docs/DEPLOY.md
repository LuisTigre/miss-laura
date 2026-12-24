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

## Several businesses

Add `PLATFORM_ADMIN_EMAILS` (comma-separated) to `BACKEND_ENV` and run the Deploy workflow. Those accounts open
`/admin`, add a business with its address (`/<address>`) and the owner's email, and the owner gets an invitation.
In Supabase, add `https://<domain>/invite/*` under Authentication > URL Configuration > Redirect URLs so the
invitation's sign-in comes back to the invitation page, and keep sign-ups on (invited owners create their account).

## Business images (logo, cover)

Owners upload their logo and cover in Settings › Business. The images go to a public Supabase Storage bucket
(`business-images`, created on the first upload), one folder per business.

1. In Supabase, open Project Settings › API Keys and create (or copy) a **secret** key (`sb_secret_...`).
   It is for the server only: never put it in the frontend or in the repository.
2. Add `SUPABASE_SECRET_KEY=<that key>` to `BACKEND_ENV` and run the Deploy workflow.

Without the key the app runs as before and an upload answers "Image upload is not set up yet."

## Google Calendar for each business

Each owner can connect their own Google Calendar in **Settings › Notifications**. The server needs one OAuth client:

1. In Google Cloud, enable the **Google Calendar API** and set up the **OAuth consent screen** (External). Add the scopes
   `openid`, `email`, `.../auth/calendar.events` and `.../auth/calendar.calendarlist.readonly`.
2. Create an **OAuth client ID** of type *Web application* with this authorized redirect URI:
   `https://<APP_DOMAIN>/api/integrations/google/callback`
3. Add to `BACKEND_ENV`: `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET` and `GOOGLE_TOKEN_ENCRYPTION_KEY`
   (`openssl rand -base64 32`; keep it: changing it makes every owner connect again). Then deploy.

While the consent screen is in **Testing**, only the test users listed there can connect, and Google drops the
permission after 7 days: the owner then sees **Reconnect**. For real use, publish the app and ask Google to verify it
(calendar access is a sensitive scope).

The older set-up (`GOOGLE_SERVICE_ACCOUNT_JSON` and `GOOGLE_CALENDAR_ID`) still works for the first business until its
owner connects their own account.

## Changing a setting in BACKEND_ENV

GitHub never shows a secret again, not even to you: it can only be replaced whole. The server keeps a copy of the
last one deployed, so start from that copy, change it on your own computer and paste it back.

1. Copy the live file from the server to your computer (scp comes with Ubuntu; replace the address with your VPS):
   ```bash
   scp deploy@YOUR_VPS:/opt/misslaura/current/backend.env ~/backend.env
   ```
2. Change the lines you need with any editor (`nano ~/backend.env`). Write one `NAME=value` per line, with no quotes
   around the value and no spaces around `=`. See `apps/backend/.env.example` for every name and what it is for.
3. Look for mistakes before you paste. This prints any line that has quotes around its value or still holds an
   example value; it should print nothing:
   ```bash
   grep -nE "^[A-Z_]+=[\"']|o-teu|YOUR_|PROJECT_REF|example\.com" ~/backend.env
   ```
4. Open the file, select everything and copy it (`cat ~/backend.env`, or open it in the text editor).
5. On GitHub: the repository › Settings › Secrets and variables › Actions › `BACKEND_ENV` › Update secret. Paste the
   whole file and save.
6. Actions › Deploy › Run workflow (branch `main`). If the backend does not start, the deploy puts the previous
   version back on its own; look at the job log for the reason.
7. Check on the server that the new values are live, for example:
   ```bash
   grep -E '^(PLATFORM_ADMIN_EMAILS|MAIL_FROM|OWNER_EMAIL|PUBLIC_URL)=' /opt/misslaura/current/backend.env
   ```
8. Delete the copy on your computer: it holds keys.
   ```bash
   shred -u ~/backend.env
   ```

The settings people most often get wrong:

| Name | Right | Wrong |
|---|---|---|
| `PLATFORM_ADMIN_EMAILS` | the emails you sign in with, comma-separated: `ana@gmail.com,rui@gmail.com` | an example text, or quotes |
| `MAIL_FROM` | an address on a domain verified in Resend › Domains: `Miss Laura <noreply@misslaurah.date>` | a Gmail or Hotmail address: Resend refuses to send as them, so **no email goes out at all** |
| `OWNER_EMAIL` | a real inbox for copies of new bookings | a typo: copies go nowhere |
| `DATABASE_URL` | the address as it is | the address with quotes around it |

## Going back to an older version

Revert the change on `main`; the revert is deployed like any other change. Database migrations are not
undone by a rollback, so a migration must keep working with the previous version of the backend.

## Looking at the server

```bash
cd /opt/misslaura/current
docker compose --env-file release.env ps
docker compose --env-file release.env logs --tail 100 misslaura-backend
```

## Sharing this Caddy with other sites

The Caddy that already serves Miss Laura on ports 80 and 443 can later load extra site files.
The Miss Laura site block stays in `deploy/Caddyfile`. Other apps stay in their own Compose
projects. They join a Docker network named `edge`, and Caddy joins that network too, so it can
reach them.

An external Docker network named `edge` is created once on the server with:

```bash
docker network create edge
```

### One-time server steps

Run these once, before the first deploy of this change. A bind mount of a missing host folder,
or a Caddy reload while `/opt/edge/sites` does not exist, can take Miss Laura down.

As root:

```bash
docker network create edge
mkdir -p /opt/edge/sites
chown deploy:deploy /opt/edge /opt/edge/sites
chmod 755 /opt/edge /opt/edge/sites
```

The `deploy` user and the Caddy container must both be able to read `/opt/edge/sites`.
Ownership by `deploy` lets that user add site files later. Mode `755` lets Caddy read the folder.
Site files added later should be readable too (`644`).

An empty sites folder is safe. Caddy treats `import /etc/caddy/sites/*.caddy` with no matching
files as a warning, not an error, so the Miss Laura site still starts.

If `docker network create edge` reports that the network already exists, leave it as it is.

### Reload Caddy without restarting

After extra site files are in `/opt/edge/sites`, reload Caddy without restarting the container:

```bash
docker exec <caddy container> caddy reload --config /etc/caddy/Caddyfile
```

The container name is listed by `docker compose --env-file release.env ps` in
`/opt/misslaura/current` (usually `misslaura-caddy-1`). Do not reload while `/opt/edge/sites`
is missing on the host.
