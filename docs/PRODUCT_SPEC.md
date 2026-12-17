# Miss Laura: product spec and build instructions

This document is the brief for building the Miss Laura booking app on top of the existing skeleton.
Read it in full before writing code. Build **Phase 1** completely before anything else.

## 1. What the app is, and why

Miss Laura is a hair braiding business in Poznań, Poland.

**Business goal:** have our own scheduling tool with the features of Acuity Scheduling, instead of
paying a monthly subscription for it. Running costs must stay close to zero: free tiers (Supabase,
Vercel) and one small VPS (Contabo) for the Java backend. So:

- No feature may need a paid service in Phase 1.
- It must feel as easy as Acuity for a client booking from a phone: few taps, no account, clear times.
- It must save the owner time: she sees and manages everything from her phone.

The features to match from Acuity, in our own design: a separate booking link per service, a month
calendar with dots on days that have free times, the time zone shown above the times, minimum notice
and maximum advance, buffers between appointments, blocked times and days off, client self-cancel
via a link, and an owner calendar with day, week and month views.

Two faces, one app:

1. **Owner panel** (signed in, only Miss Laura): calendar, appointments, services, working hours,
   blocked times, clients, settings.
2. **Public booking page** (no account): a link she shares on Instagram and WhatsApp. A client picks
   a service, sees a month calendar with dots on days that have free times, picks a time, leaves
   name and contact, and gets a confirmation.

All UI text is in **English**. The business time zone is **Europe/Warsaw**.

## 2. Stack and rules (do not change)

The skeleton is already in place and working. Keep it.

- `apps/backend`: Spring Boot 4, Java 17, Maven, JPA, Flyway, Spring Security as OAuth2 resource server.
  Modular monolith, package `com.tigtech.misslaura`, modules:
  `identity <- catalog <- scheduling <- booking <- notifications`, plus `shared`.
  Each module has `api / application / domain / infrastructure`.
  `ModuleArchitectureTest` (ArchUnit) enforces the dependency direction: **it must keep passing**.
  A lower module never imports a higher one; use events in `shared/events` or an interface owned by
  the lower module.
  `domain` holds plain Java (no Spring, no JPA annotations if you can avoid it); JPA entities and
  repositories go in `infrastructure`; controllers and DTOs in `api`; use cases in `application`.
- `apps/frontend`: React 19, Vite, TypeScript, Tailwind 4, React Router, axios (`src/api/client.ts`
  already attaches the Supabase token). Reuse `Layout`, `Sidebar`, `MobileNavigation`, `Header`,
  `navigation.ts`, `useTheme`, `useMediaQuery`, and the CSS variables in `index.css`
  (`bg-main-bg`, `bg-card-bg`, `border-hud-border`, `text-text-main`, `text-text-dimmed`, `text-brand`).
  Light and dark theme must both work. Mobile first: the owner will use it on her phone.
- Auth: **Supabase Auth**. The backend validates Supabase tokens (`SupabaseJwtConfig`). The owner's
  account has `app_metadata.role = "owner"`, which becomes `ROLE_OWNER`.
- Database: Postgres on Supabase. Flyway owns the `booking` schema. **Never edit `V1__...`**: add
  `V2__...`, `V3__...`. Store every instant as `timestamptz` (UTC); convert to Europe/Warsaw only at
  the edges.
- Everything runs in Docker. Nothing is installed on the host. Never touch or commit `.env` files.
- New dependencies only if clearly needed. Allowed on the frontend: `date-fns` and `@date-fns/tz`.

How to check your work (all in Docker, from the repo root):

```bash
docker compose run --rm backend mvn -B test
```

```bash
docker compose run --rm frontend sh -c "npm install && npm run lint && npm run build"
```

Work in small steps and commit after each one that passes both checks.

## 2b. Design references: Personal Finance v2

The look and the window behaviours come from the owner's other app, **Personal Finance v2**:
https://github.com/LuisTigre/personal-finance-v2 (public). Clone it next to this repo and use it as
the reference. Copy patterns and adapt them; do not copy finance features.

- `docs/design_rules.md`: the visual rules (spacing, density, typography, color tokens, rows, sheets).
  Follow them, except the colors: Miss Laura uses its own brand color (`--brand` in `index.css`).
- `apps/frontend/src/components/Shared/`: `MobileBottomSheet`, `StackSheet`, `sheetStack.ts`,
  `ConfirmWindow`, `confirmDialog.tsx`, `RoundAction`. Use the same behaviour for details and forms:
  bottom sheets on phones, side panel on desktop, stacked sheets, confirm dialogs.
- `apps/frontend/src/components/Vixuz/`: `VixuzTopBar`, `VixuzBottomNav`, `VixuzSheet`,
  `VixuzSettingsSheet`, `VixuzDateHeader`, `VixuzSectionLabel`, `VixuzSaveButton`: top bar with the
  page title and a "+" action, list rows, date headers, save buttons.
- `apps/frontend/src/contexts/HeaderActionsContext.tsx`: how each page registers its "+" action in
  the header / top bar. Use it for "New appointment", "New service", "Add time off".
- `layout_benchmarks/` and `stitch_exports/`: screenshots and HTML of the target layouts.

**Light and dark mode have the same priority.** Personal Finance is dark-first; Miss Laura is not.
Every screen, sheet, dialog and state must be designed and checked in both themes. Use only the
theme variables in `index.css` (`bg-main-bg`, `bg-card-bg`, `border-hud-border`, `text-text-main`,
`text-text-dimmed`, `text-brand`, `--chrome-bg`), never hard-coded dark colors like `#080b14`, so the
`light` class on `<html>` switches everything. Add more variables to `index.css` (for both `:root`
and `:root.light`) when you need them. Before finishing a screen, check it at 390 px and 1280 px wide,
in both themes.

## 3. Data model (Flyway V2)

All tables in schema `booking`. UUID primary keys (`gen_random_uuid()`), `created_at timestamptz default now()`.

- `business_settings` (one row)
  `business_name`, `time_zone` (default `Europe/Warsaw`), `slot_interval_minutes` (default 15),
  `min_notice_minutes` (default 720 = 12 h), `max_advance_days` (default 60),
  `buffer_minutes` (default 0, pause after each appointment), `cancellation_notice_hours` (default 24),
  `booking_intro` (text shown on the public page), `contact_phone`, `instagram_handle`.
- `service`
  `name`, `slug` (unique, used in the booking link), `description`, `duration_minutes`,
  `price_cents`, `currency` (default `PLN`), `color` (hex, for the calendar), `active`, `sort_order`.
- `staff` (V10)
  `name`, `active`, `sort_order`. One row today (Miss Laura); availability belongs to a staff member.
- `weekly_hours` (the fixed recurring base schedule)
  `staff_id`, `day_of_week` (1 = Monday … 7 = Sunday), `start_time`, `end_time`. Several rows per day are allowed
  (for example 09:00–13:00 and 14:00–18:00). No overlapping ranges on the same day for the same staff member.
- `availability_exception` (V11, date-specific changes to the base schedule)
  `staff_id`, `exception_date`, `kind` (`DAY_OFF`, `CUSTOM_HOURS`, `EXTRA_SHIFT`), `start_time`, `end_time`
  (empty for a day off), `reason`. For a date: a day off closes it; custom hours replace that date's weekly
  hours (several rows = several ranges); otherwise the weekly hours apply; extra shifts are added on top.
  Slots are never stored: they are generated from the base schedule plus the exceptions on every request.
- `time_block`
  `start_at`, `end_at` (timestamptz), `reason`. Covers holidays, days off, a blocked hour.
- `client`
  `full_name`, `phone`, `email`, `instagram`, `notes`. Match an existing client by phone or email
  when a new booking comes in.
- `appointment`
  `service_id`, `client_id`, `start_at`, `end_at`, `status` (`CONFIRMED`, `CANCELLED`, `COMPLETED`,
  `NO_SHOW`), `price_cents` and `service_name` (copied at booking time), `client_notes`,
  `owner_notes`, `staff_id` (required, V12: who does the appointment), `cancel_token` (random, unique), `source` (`PUBLIC`, `OWNER`), `cancelled_at`.
  Prevent double booking in the database: enable `btree_gist` (in the `extensions` schema on
  Supabase) and add an exclusion constraint on `staff_id` and `tstzrange(start_at, end_at)` for rows with status
  `CONFIRMED` (a staff member cannot be double booked; two staff members can work at the same time). Also check in the application before inserting, inside the same transaction.

Tests run on H2, which has no exclusion constraints: keep the H2 test profile working
(Flyway is disabled there and JPA creates the tables).

## 4. Availability engine (the core: build and test this first)

A pure Java class in `scheduling/domain`, with no Spring and no database:

```
AvailabilityEngine.freeSlots(request) -> Map<LocalDate, List<Slot>>
```

Inputs: the date range asked for, the service duration, the weekly hours, the time blocks, the
existing confirmed appointments, the settings (time zone, slot interval, buffer, min notice, max
advance) and `now` (an `Instant`, passed in, never read from the clock inside the engine).

Rules:

1. A slot starts on the slot grid (every `slot_interval_minutes` from the start of a working range).
2. The whole service (`duration` + `buffer`) fits inside one working range of that day.
3. It does not overlap any time block or any confirmed appointment (including that appointment's buffer).
4. It starts at least `min_notice_minutes` after `now`.
5. It starts no later than `max_advance_days` after today.
6. Working hours are wall-clock times in Europe/Warsaw. On daylight-saving days (last Sunday of March
   and of October) the result must still be correct: use `ZonedDateTime`, never add raw hours to an
   `Instant`.
7. Slots are returned as `Instant`s; the API sends ISO-8601 UTC strings.

Unit tests (JUnit, no Spring context) must cover at least: a normal day; two ranges in one day with a
lunch break; a service that does not fit before closing; a block in the middle of the day; an
existing appointment plus buffer; min notice cutting off this morning; max advance; a day with no
hours; both DST changes in Europe/Warsaw (2027-03-28 and 2027-10-31).

## 5. Backend API

Public (no token, under `/api/public/**`, already open in `SecurityConfig`):

- `GET /api/public/business`: name, intro, contact, time zone.
- `GET /api/public/services`: active services, sorted.
- `GET /api/public/services/{slug}`: one active service.
- `GET /api/public/availability?service={slug}&from=YYYY-MM-DD&to=YYYY-MM-DD`: free slots per day
  (max 62 days per call). The frontend uses it for the dots on the month calendar and the time list.
- `POST /api/public/appointments`: body `{ serviceSlug, startAt, fullName, phone, email, notes, website }`.
  Re-checks the slot inside the transaction, returns `409` if it was just taken.
  `website` is a honeypot field: if it is filled, pretend success and save nothing.
  Validate phone and email (at least one of them is required; `fullName` is required).
- `GET /api/public/appointments/{cancelToken}`: booking summary for the client.
- `POST /api/public/appointments/{cancelToken}/cancel`: allowed until `cancellation_notice_hours` before the start.

Owner (token with `ROLE_OWNER`): add `.requestMatchers("/api/owner/**").hasRole("OWNER")` to
`SecurityConfig` **before** the `/api/**` rule.

- Services: list, create, update, deactivate, reorder.
- Weekly hours: get the whole week, replace the whole week (`staffId` is optional, default: first active staff member).
- Availability exceptions: list for a range of dates, create, delete. Staff: list.
- Time blocks: list for a range, create, delete.
- Appointments: list for a range (for the calendar), get one, create (owner can book for a client,
  and may override min notice), reschedule, cancel, mark completed or no-show, edit owner notes.
- Clients: search, get with history, update.
- Settings: get, update.

Errors use the existing `GlobalExceptionHandler` shape `{ message, status }`. Document every
endpoint in Swagger (springdoc is already set up). Write `@SpringBootTest` + MockMvc tests for the
booking flow, the 409 on a taken slot, the honeypot, cancellation rules, and a 403 for a signed-in
user who is not the owner.

## 6. Frontend

### Public booking page (`/book` and `/book/:serviceSlug`), no sign-in

Mobile first, clean, feminine but simple, using the brand color.

1. `/book`: business name and intro, list of services (name, duration, price), each opens its own link.
2. `/book/:serviceSlug` (this is also the link she shares for one service):
   - Service summary at the top.
   - Month calendar. Days with at least one free slot show a **dot**; other days are greyed out.
     Arrows to change month, limited to `max_advance_days`.
   - Above the time list, show the time zone: "Times shown in Poland time (Europe/Warsaw)". If the
     visitor's browser zone is different, add their local time next to each slot.
   - Tap a time, then a short form: full name, phone, email, notes. Hidden honeypot field `website`.
   - Confirmation screen with date, time, service, price, address or contact, and the cancel link.
   - On `409`, say the time was just taken and reload the slots.
3. `/cancel/:token`: shows the booking and a Cancel button, or the reason it can no longer be cancelled.

### Owner panel (signed in, existing layout)

- **Calendar** (`/`): day, week and month views. Appointments colored by service. Blocks shown greyed.
  Tap an empty time to create an appointment or a block. Tap an appointment to open its details
  (client, contacts, notes, status buttons, reschedule, cancel). On phones, default to the day view.
- **Appointments**: list of upcoming and past, filters by status and date.
- **Services**: list with add and edit (name, slug, description, duration, price, color, active),
  drag or arrows to reorder, and a "Copy booking link" button for each service.
- **Availability**: the weekly hours editor (several ranges per day) and the list of blocked times
  with an "Add time off" action (single day, date range, or a few hours).
- **Clients**: search, client page with contacts, notes and booking history.
- **Settings**: business details, booking rules (slot interval, buffer, min notice, max advance,
  cancellation notice), and the main booking link with a Copy button.

Show loading and empty states, and friendly error messages. Dates and prices formatted for the
business (Europe/Warsaw, PLN).

## 7. Phases

**Phase 1 (build now):** sections 3 to 6. Order: migrations, availability engine with its tests,
catalog and scheduling APIs, public booking API, owner APIs, public booking page, owner pages.

**Phase 2 (later, do not build now):** emails with Resend (confirmation to the client and a copy to
the owner, reminder 24 h before), sent from the `notifications` module by listening to booking events.

**Phase 3 (later, do not build now):** deposits and online payments, SMS reminders, Google Calendar
sync, reviews.

## 8. Definition of done for Phase 1

- Both Docker checks in section 2 pass, including `ModuleArchitectureTest`.
- A client can book from a phone on `/book/<slug>` without an account, and cannot take a time that
  is already taken, blocked, outside working hours, too soon or too far ahead.
- The owner sees the booking on the calendar, can cancel, reschedule, block time and edit services
  and hours, all from her phone.
- Every screen looks right in light and dark mode, on a phone and on a desktop.
- No secrets in the repository. No changes to the stack.
