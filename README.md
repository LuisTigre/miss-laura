# Miss Laura

Booking app for Miss Laura: an owner panel to manage the calendar, and a public booking page that clients open from a link (Instagram, WhatsApp).

Same stack and layout as Personal Finance v2.

| Part | Stack | Hosting |
| :--- | :--- | :--- |
| Frontend | React 19, Vite, TypeScript, Tailwind 4, React Router | Vercel |
| Backend | Spring Boot 4, Java 17, modular monolith with hexagonal layers | Contabo VPS (Docker) |
| Database | Postgres on Supabase, schema managed by Flyway (`booking` schema) | Supabase |
| Auth | Supabase Auth; the backend checks the tokens against the project's public keys | Supabase |

## Backend modules

```
identity  <-  catalog  <-  scheduling  <-  booking  <-  notifications
```

- `identity`: the signed-in owner, read from the Supabase token
- `catalog`: services (duration, price, deposit)
- `scheduling`: working hours, blocked times, availability engine
- `booking`: appointments, public booking flow, deposits and online payments (Stripe), reviews
- `notifications`: everything the app sends or syncs on its own: emails, text reminders, Google Calendar
- `shared`: cross-cutting infrastructure, used by every module

Each module has `api / application / domain / infrastructure`. `ModuleArchitectureTest` (ArchUnit) enforces the dependency direction.

## Import services from a spreadsheet

Services > Import (`/services/import`) takes a `.csv` or `.xlsx` (first sheet, up to 1000 rows, 5 MB), shows every row with its problems, and creates the valid ones when confirmed. Invalid rows, slugs that already exist and slugs repeated in the file are skipped and listed with the reason. Rows go through the same `CatalogService` rules as a service added by hand.

First row = column names (Portuguese names; English and Polish aliases also work):

| Column | Required | Meaning |
| :--- | :--- | :--- |
| `name` | yes | Service name (max 120). The slug is made from it unless a `slug` column is given |
| `duracao_minutos` | yes | Minutes (`240`), or `4h`, `1h30`, `1:30` |
| `categoria` | no | Style. Sets the color when `cor` is empty (Knotless, Boho, Twist, Cornrows) and is added to the description as "Categoria: X." unless the name already starts with it |
| `preco` | no | Price in PLN: `450`, `450,50`, `1.234,50` (empty = 0) |
| `descricao` | no | Text shown to clients |
| `sinal` | no | Deposit in PLN, not above the price (empty = 0) |
| `cor` | no | `#RRGGBB` (empty = style color, else `#c2410c`) |
| `ativo` | no | `sim` / `não` (empty = sim) |
| `ordem` | no | Integer sort order (empty = end of the list) |
| `slug`, `moeda` | no | Explicit slug, 3-letter currency (default PLN) |

Endpoints (owner only): `POST /api/owner/services/import/preview` (checks, saves nothing), `POST /api/owner/services/import` (multipart field `file`), `GET /api/owner/services/import/template` (CSV template).

## Integrations

Every integration is optional. With no keys set, the app runs and the matching messages are marked "Not sent" in Settings > Notifications, where they can be sent again once the integration is set up. Keys live in `apps/backend/.env` (see `.env.example`).

| Feature | Provider | Env vars | Without it |
| :--- | :--- | :--- | :--- |
| Emails: confirmation, owner copy, reminder 24h before, moved and cancelled, review request | [Resend](https://resend.com) (free plan) | `RESEND_API_KEY`, `MAIL_FROM`, `OWNER_EMAIL`, `PUBLIC_URL` | Messages are skipped |
| Deposits paid online | [Stripe Checkout](https://stripe.com) (test mode is free) | `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `PAYMENT_HOLD_MINUTES` | The deposit is only shown; the owner marks it paid by hand |
| Text message reminders (opt-in) | [SMSAPI.pl](https://www.smsapi.pl) | `SMSAPI_TOKEN`, `SMS_SENDER_NAME` | Messages are skipped |
| Google Calendar sync (opt-in) | Google Calendar API with a service account | `GOOGLE_SERVICE_ACCOUNT_JSON`, `GOOGLE_CALENDAR_ID` | Sync is unavailable |

How they work:

- **Booking events.** `booking` publishes `AppointmentConfirmed`, `Rescheduled`, `Cancelled` and `Completed` events carrying a copy of the appointment. `notifications` listens and writes messages to an outbox table (`notification`). A scheduled job sends what is due, retries temporary failures with a growing pause (5 attempts), and records the outcome. The owner sees the log in Settings > Notifications.
- **Deposits.** A service can have a deposit. With Stripe configured, a public booking holds its time as "awaiting deposit" for `PAYMENT_HOLD_MINUTES` while the client pays on Stripe Checkout; the signed webhook (`POST /api/public/payments/stripe/webhook`, events `checkout.session.completed` and `checkout.session.expired`) confirms it, and unpaid holds are released automatically. A payment that arrives after release is marked for refund when the time is gone.
- **Text reminders.** Switch on in Settings > Notifications. Sent at the same time as the email reminder to the client's phone (Polish numbers get +48 by default).
- **Google Calendar.** Create a service account in Google Cloud with the Calendar API on, paste its JSON key into `GOOGLE_SERVICE_ACCOUNT_JSON` (JSON or base64), set `GOOGLE_CALENDAR_ID` to your calendar's id, and share that calendar with the service account's email ("Make changes to events"). Then switch on sync in Settings > Notifications; "Check connection" and "Add upcoming appointments" are there too.
- **Reviews.** When the owner marks a visit as completed, the client gets an email with a link to `/review/<token>`. Reviews show on `/book` with the average, and the owner can reply to them or hide them under Reviews.

## Run locally (Docker only)

Only Docker is needed: Java, Maven and Node run inside containers.

1. Copy `apps/backend/.env.example` to `apps/backend/.env` and `apps/frontend/.env.example` to `apps/frontend/.env.local`, and fill in the Supabase values.
2. Start both apps:

```bash
docker compose up
```

The first start downloads the dependencies and takes a few minutes. After a Java change: `docker compose restart backend`.

Without Docker, with Java 17 and Node 22 installed: `./pf.sh` (Linux, macOS) or `pf.bat` (Windows).

- Frontend: http://localhost:5175 (owner panel), http://localhost:5175/book (public booking page)
- Backend: http://localhost:8081/swagger-ui.html

## Tests

```bash
cd apps/backend && ./mvnw test
```

```bash
cd apps/frontend && npm run lint && npm run build
```

## Secrets

Never commit `.env` files. The frontend only gets the Supabase anon key, which is public by design; the service_role key never leaves the server.
