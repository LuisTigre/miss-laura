# Refactor: booking links with fixed time slots

This brief changes how availability works. Read it together with `docs/PRODUCT_SPEC.md`: everything
there still applies (stack, modules, Docker checks, Personal Finance design references, light and
dark parity, English UI) **except** where this document replaces it.

## Why

Miss Laura does not sell a menu of services with durations. She works the way her current Acuity
setup works:

- **Separate booking links per client group** (today: one for African clients, one for American
  clients). Each link has its own calendar color, its own prices display, its own form, its own
  payment options and its own days and times.
- **Fixed time slots, not computed times.** A day has a few fixed start times, for example
  **10:00 and 16:30**, Monday to Friday. Each slot takes one client.
- **She is one person.** A slot booked through any link is taken on every link.
  The database already guarantees this: the `appointment_no_double_booking` exclusion constraint
  covers all appointments, whatever link they came from. Keep it.

Reference: the public page today shows "Afro Braids with Miss Laura", a month calendar where only the
open weekdays are active, "TIME ZONE: WARSAW (GMT+01:00)", and two buttons, 10:00 and 16:30.

## 1. Booking links (the `service` concept becomes "booking link")

Keep the `booking.service` table and the `catalog` module (renaming tables is not worth the risk),
but in the API and **all UI text** call it a **booking link**. Add with a new migration (`V9__...`):

- `listed` boolean, default false: shown on the `/book` index page. Group links are usually unlisted:
  she shares each link only with its group.
- `show_prices` boolean, default true: when false, no price appears anywhere on the public pages of
  that link (variable or pre-negotiated prices).
- `price_table` jsonb, default `[]`: rows of `{ "label": "...", "priceCents": 0 }`, shown on the
  public page when `show_prices` is true (for example "Knotless medium: 450 PLN").
- `ask_agreed_price` boolean, default false: adds a required "Agreed price (PLN)" field to the form;
  the client types the price agreed beforehand.
- `questions` jsonb, default `[]`: custom form questions,
  `{ "id": "...", "label": "...", "type": "TEXT|LONG_TEXT|CHOICE|CHECKBOX", "required": true, "options": [] }`.
- `payment_modes` text[] default `{MANUAL}`: any of `ONLINE` (Stripe, already built) and `MANUAL`
  (cash or bank transfer, the owner marks it paid). If both, the client chooses.
- `min_notice_minutes`, `max_advance_days`, `cancellation_notice_hours`: nullable per-link overrides
  of the business settings (null = use the business setting). Default min notice for new links: 24 h.
- Keep `name`, `slug`, `description`, `color`, `active`, `sort_order`, `price_cents`, `deposit_cents`.
- `duration_minutes` stays but its meaning changes: **how long an appointment occupies the calendar**
  (used to draw it on the owner calendar and for the overlap guard). It no longer generates times.

On `appointment` add: `agreed_price_cents` (nullable), `answers` jsonb (question id to answer, with
the question label copied so history survives edits), `payment_mode` (`ONLINE` or `MANUAL`).

## 2. Fixed slots replace working hours

New tables (same migration):

- `slot_template`: `service_id`, `day_of_week` (1 = Monday … 7 = Sunday), `start_time`. One row per
  slot. Example for the African link: Monday to Friday at 10:00 and 16:30, nothing at weekends.
  The American link can have weekend slots and the African link none: every link has its own week.
- `slot_override`: `date`, `service_id` (nullable: null means every link), `closed` boolean, and
  `start_times` time[] (used when not closed: the slots of that day replace the template's).
  Lets her close one day, open a Saturday, or move 16:30 to 15:00 for one date.
- `time_block` stays as it is: a date or time range blocked on **every** link (holidays, the
  3 to 16 December break). The owner UI calls it "Time off".

Migrate the existing data: for each active service, create `slot_template` rows at the start of each
`weekly_hours` range (best effort), then drop the use of `weekly_hours` (keep the table until a later
cleanup migration; do not delete data in this one).

## 3. Availability engine (rewrite, still pure Java in `scheduling/domain`, still tested first)

For a link and a date range, a slot (date, start time) is offered when **all** of these hold:

1. Its start time comes from the day's `slot_override` for that link (or the all-links override),
   otherwise from the link's `slot_template` for that weekday. A closed override means no slots.
2. Its interval `[start, start + duration)` does not overlap any time block.
3. It does not overlap any `CONFIRMED` or `AWAITING_PAYMENT` appointment **of any link**
   (including the buffer, as today).
4. It starts at least `min_notice` after `now` and no later than `max_advance` days ahead
   (link override, else business setting).
5. Times are wall-clock in Europe/Warsaw; DST days must still be correct (use `ZonedDateTime`).

Unit tests: two fixed slots on a weekday; weekend closed on one link and open on another; a slot
taken on link A disappears from link B; a closed-day override; a moved-time override; an all-links
override; a time block over a date range; 24 h notice; max advance; both DST changes.

Owners still book at any custom time from the panel (no slot needed), as today.

## 4. API changes

- Rename paths and DTO wording to booking links where it is cheap; keep old paths working only if a
  test or the frontend still needs them, otherwise replace them.
- Public: `GET /api/public/links` (listed and active only), `GET /api/public/links/{slug}` (includes
  `showPrices`, `priceTable` only when shown, `askAgreedPrice`, `questions`, `paymentModes`),
  `GET /api/public/availability?link={slug}&from&to`, `POST /api/public/appointments` with
  `linkSlug`, `startAt`, contact fields, `agreedPriceCents`, `answers`, `paymentMode`.
  Validate required questions and the agreed price server side.
- Owner: CRUD of booking links with all the new fields; the week of slots per link
  (get and replace); slot overrides (list for a range, upsert, delete); time off as today.

## 5. Frontend

Public (`/book/:slug`), keeping the current look:

- Title and description of the link; the price table only when `showPrices`.
- Month calendar: only days with free slots are active (dots as today).
- "Times shown in Poland time (Europe/Warsaw)" above the slot buttons; slot buttons like 10:00 and 16:30.
- Form: name, phone, email, notes, then the agreed price field if asked, then the custom questions,
  then the payment choice if the link allows more than one. Manual payment shows the owner's payment
  instructions (a new text field in Settings) on the confirmation.
- `/book` lists only `listed` links.

Owner panel:

- **Services** becomes **Booking links**: list with color dot, link, active and listed toggles, and
  Copy link. The editor has sections: Details, Prices (show prices toggle and the price table
  editor), Form (agreed price toggle and the question builder), Payments (Online / Manual),
  Rules (notice, advance, cancellation overrides).
- **Availability**: pick a link, then a week grid where each day lists its slot times with
  "+ Add time" and remove; a "Copy to other days" action; below it, date overrides on a small
  calendar (close the day, change that day's times, for this link or all links); and Time off.
- **Calendar**: appointments colored by their link color (red and green in her setup); the
  appointment detail shows the agreed price, the answers, the payment mode and a "Mark as paid"
  action for manual payments.
- **Clients**: unchanged (history already includes cancellations).

## 6. Seed for the real setup (owner can change everything later)

Create through the owner UI, not a migration: link "Afro Braids with Miss Laura" (slug `african`,
red, unlisted, prices hidden, agreed price asked, manual payment) and an American link (slug
`american`, green, prices shown, online and manual), both Monday to Friday 10:00 and 16:30.
Add a short section to the README explaining how to do this.

## 7. Done when

- Both Docker checks pass (`ModuleArchitectureTest` included) and the tests above exist.
- Booking 10:00 on Monday through the African link removes Monday 10:00 from the American link.
- The African page shows no prices and asks for the agreed price; the American page shows the table.
- Every changed screen works in light and dark mode, at 390 px and 1280 px.
- No secrets committed, no stack change. Commit in small steps.
