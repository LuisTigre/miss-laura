# Miss Laura

Booking app for Miss Laura: an owner panel to manage the calendar, and a public booking page that clients open from a link (Instagram, WhatsApp).

Same stack and layout as Personal Finance v2.

| Part | Stack | Hosting |
| :--- | :--- | :--- |
| Frontend | React 19, Vite, TypeScript, Tailwind 4, React Router | Contabo VPS (Docker) |
| Backend | Spring Boot 4, Java 17, modular monolith with hexagonal layers | Contabo VPS (Docker) |
| Database | Postgres on Supabase, schema managed by Flyway (`booking` schema) | Supabase |
| Auth | Supabase Auth; the backend checks the tokens against the project's public keys | Supabase |

## Backend modules

```
identity  <-  catalog  <-  scheduling  <-  booking  <-  notifications
```

- `identity`: the signed-in owner, read from the Supabase token
- `catalog`: services (duration, price, deposit), client groups with their own services and prices, booking links and their access, the booking rules (business, group, link, client)
- `scheduling`: calendars, fixed start times, open windows, date changes, time off, availability engine
- `booking`: appointments, public booking flow through a link, personal links, deposits and online payments (Stripe), reviews
- `notifications`: everything the app sends or syncs on its own: emails, text reminders, Google Calendar
- `shared`: cross-cutting infrastructure, used by every module

Each module has `api / application / domain / infrastructure`. `ModuleArchitectureTest` (ArchUnit) enforces the dependency direction.

## How the booking setup works

Nothing about a particular group of clients is in the code: groups, calendars, services, start times and links are all data that the owner creates in the panel.

- **Calendar**: one diary. Appointments on one calendar can never overlap, whichever group or link they came from (the database refuses it too). Time off can apply to one calendar or to all of them. Settings > Calendars.
- **Group** (Groups screen): a set of clients with its own calendar, services, prices and rules. Clients never see the group, only the links.
- **Service**: lives once in the catalog with its duration, price and deposit. A group offers it and may override the price. A service is either on fixed start times or flexible (placed anywhere inside the group's open windows).
- **Booking link**: the address a client opens (`/book/<readable-name>-<random-tail>`). A link belongs to one group, can be unlisted, can expire, can stop after a number of bookings, can be revoked or regenerated, and can narrow the group's services. Every inactive link gives the same "no longer active" message. A **personal link** is made for one client from her client sheet: her details are filled in, and it can offer extra start times on single dates.
- **Rules** follow one chain: business, then group, then link, then client. An empty field inherits; `0` and "hidden" are real values. A client's own rules apply only when she books through her personal link or the owner books her. A client blocked from online booking is refused on every link.
- **Form, payment and email rules** follow the same chain (survey, agreed price, how the client pays, instructions, confirmation and welcome texts). A survey can be switched off at any level with "No survey".
- **What the client does** is a rule too: pick a service, a preset service, or only pick a time (no service is attached to the booking).

### Setting up Miss Laura's real setup

Do this in the panel; no code or migration is involved.

1. **Services**: add "Afro Braids" with its real duration and price, scheduling "Fixed start times".
2. **Settings > Calendars**: keep the calendar "Miss Laura". Both groups use it, so the two groups share one agenda.
3. **Settings > Business > Defaults for every group**: "Clients only pick a time", with the length of the appointment (360 minutes). Both groups inherit it.
4. **Groups**: create two groups on the calendar "Miss Laura".
   - "African" (red): offers Afro Braids, prices hidden (Rules tab), fixed start times Monday to Friday 10:00 and 16:30 (Availability screen).
   - "American" (green): offers Afro Braids, prices shown, the same weekday times plus the weekend times she wants.
5. **Links** (Links tab of each group): one link per group named "Afro Braids with Miss Laura", unlisted. Send each group its own link; the random tail keeps it unguessable. To stop sharing one, revoke it or regenerate it for a fresh address.
6. **Survey** (Settings > Surveys): build "Hair intake" with the questions she wants and choose whether it comes before or after the time. Attach it to a group, link or client under **Form** (or as the business default). A survey that already has answers can be edited, and old answers keep the wording they were given with.
7. **Agreed price** (Form tab): turn on "Ask for the agreed price" for the group that agrees prices by message. The client types the price, and it becomes the total of the booking.
8. **Payments** (Payments tab): choose online, cash or transfer, or let the client choose; write the transfer instructions that appear on the confirmation and in the email. Online needs the payment provider (below). The owner marks a manual booking as paid on the appointment.
9. **Client prices** (client sheet > Her prices): a price or deposit for one client beats the group's and the catalog's. It applies only on her personal links and when you book her. On group links everyone gets the group's prices, even when her phone or email is recognised.
10. **Emails** (Emails tab, at business, group or link level): replace the opening sentence of the confirmation and add a welcome for a first booking. Placeholders: `{firstName} {date} {time} {linkName}`.

### Clients area, segments and marketing consent

The **Clients** screen has three tabs: **Clients** (the list), **Campaigns** (saved segments) and **Loyalty** (balances and recent activity; empty while the program is off).

- **Services done**: on an appointment, add the services you actually did. The price is copied when you add one and can be edited; the booked service is only what the client chose online (a chip adds it with one tap). The total is the agreed price if one is set, otherwise the sum of the services. A future appointment only changes length after you confirm, and you are warned if the new length would overlap another booking; a past or completed one never touches the calendar.
- **A visit** is a confirmed or completed appointment that has already started. Visit counts and "last visit" use that.
- **Filters** on the Clients tab: services done (any or all of them), group, last visit before or after a date, "not seen for N months", number of visits, loyalty points (while the program is on) and marketing consent. Rows show the group, services done and last visit.
- **Segments** are saved filters. Their counts are live, so "not seen for 3 months" stays true as time passes.
- **CSV**: name, phone, email, Instagram, group, services, last visit. The list on the Clients tab is labelled "for your own records, not for marketing". A segment's **campaign list** only ever includes clients who agreed to hear from you.
- **Marketing consent** is an optional, unticked box on the booking form. It is stored with the date and where it was given (booking form or in person). The owner can record a yes given in person, or withdraw it, on the client sheet. Booking again without ticking the box never withdraws an earlier yes.

Booking 10:00 on Monday through one group's link removes Monday 10:00 for the other group too, because they share the calendar. To let them book in parallel, give one group its own calendar (Groups > Details > Calendar); the app checks that no upcoming appointments would overlap before it moves them.

### Loyalty points

Settings > Loyalty. The program is **off by default**: while it is off nothing is written to the ledger and nothing about points reaches a client.

- **Earning**: when you mark an appointment **Completed**, the client earns points, either a fixed number per visit or a rate per zloty of the final total (after any reward). Going back from Completed, or marking No-show or Cancelled, takes those points back with a reversing line. Welcome points go with a client's first completed visit; birthday points come once a year from a daily job, if you recorded her birthday (day and month only, on the client sheet, never shown or exported). Points can expire after N months, oldest first, in the same daily job (03:30 Warsaw time).
- **Groups**: each group can opt out, earn faster or slower (multiplier) or use its own mode and rate. Welcome, birthday and expiry are business-wide.
- **Rewards**: money off, percent off or a free service, each with a points cost. They are switched off, never deleted. On an appointment, **Loyalty reward** lists what she can afford; using one writes a REDEEMED line and discounts the total, and **Undo** gives the points back. Over-balance is refused.
- **Ledger**: `loyalty_ledger` is append-only (a database trigger refuses UPDATE and DELETE) and the balance is the sum. Every change to a client's points first locks that client's row, so two simultaneous redemptions can never take the balance below zero.
- **What clients see**: her balance and next reward appear only on her **personal link** and in the confirmation and reminder emails of a booking that proved who she is (her personal link, a booking you made, or a group-link booking whose phone matched a client who already had an email on record; that email, not the one typed, receives it). A group link never shows points.

## Several businesses (multi-tenancy)

One installation serves many booking businesses. Every row carries the business it belongs to (`tenant_id`),
and Hibernate scopes every query and insert to the business of the request:

- the owner's panel: the business the signed-in account runs (`tenant_member`); Miss Laura's own owner account
  (app_metadata.role = "owner") is linked to the first business without an invitation;
- public pages: the business of the booking link or the client's token, else `?business=`, else the first business,
  so every old `/book/...` address keeps working;
- background jobs (reminders, unpaid holds, loyalty) run once per active business.

Platform admins (`PLATFORM_ADMIN_EMAILS`) add a business at `/admin`; its owner gets an emailed invitation, signs in
with the invited email and accepts. A new business starts with its own settings, calendar and Default group, and its
booking page is `/<address>`. Emails go out from the platform's sender under each business's name. Google Calendar and
Stripe stay with the first business for now.

Each business has a profile in Settings › Business: logo, cover image and brand colour (used on its booking page and in
its emails), WhatsApp, address with a map link, time zone and the currency of new services. Images live in Supabase
Storage (`SUPABASE_SECRET_KEY`, server only); see docs/DEPLOY.md.

## Import services from a spreadsheet

Services > Import (`/services/import`) takes a `.csv` or `.xlsx` (first sheet, up to 1000 rows). The upload limit is the app's multipart limit (4 MB). It shows every row with its problems, and creates the valid ones when confirmed. Invalid rows, slugs that already exist in this business, and slugs repeated in the file are skipped and listed with the reason. Rows go through the same `CatalogService` rules as a service added by hand. Photos and group prices are not part of the import.

First row = column names (Portuguese names; English and Polish aliases also work):

| Column | Required | Meaning |
| :--- | :--- | :--- |
| `name` | yes | Service name (max 120). The slug is made from it unless a `slug` column is given |
| `duracao_minutos` | yes | Minutes (`240`), or `4h`, `1h30`, `1:30` |
| `categoria` | no | Style. Sets the color when `cor` is empty (Knotless, Boho, Twist, Cornrows) and is added to the description as "Categoria: X." unless the name already starts with it |
| `preco` | no | Price in the business currency: `450`, `450,50`, `1.234,50` (empty = 0) |
| `descricao` | no | Text shown to clients |
| `sinal` | no | Deposit, not above the price (empty = 0) |
| `cor` | no | `#RRGGBB` (empty = style color, else `#c2410c`) |
| `ativo` | no | `sim` / `não` (empty = sim) |
| `ordem` | no | Integer sort order. Empty means after every service already in the catalog and after every explicit order in the same file |
| `slug`, `moeda` | no | Explicit slug, 3-letter currency (empty = the usual default) |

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

- Frontend: http://localhost:5175 (owner panel), http://localhost:5175/book (public booking page: lists the links marked as listed; every link also has its own address)
- Backend: http://localhost:8081/swagger-ui.html

## Tests

```bash
cd apps/backend && ./mvnw test
```

```bash
cd apps/frontend && npm run lint && npm run build
```

## Deploy

Every change on `main` that passes CI is deployed to the VPS by GitHub Actions. Setup, domain change and rollback: [docs/DEPLOY.md](docs/DEPLOY.md).

## Secrets

Never commit `.env` files. The frontend only gets the Supabase anon key, which is public by design; the service_role key never leaves the server.
