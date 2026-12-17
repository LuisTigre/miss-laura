# Refactor: service catalog, client groups, booking links and fixed time slots

This brief changes how availability works. Read it together with `docs/PRODUCT_SPEC.md`: everything
there still applies (stack, modules, Docker checks, Personal Finance design references, light and
dark parity, English UI) **except** where this document replaces it.

## Why

Miss Laura works like her current Acuity setup:

- She serves **different groups of clients** (today: African clients and American clients). Each
  group gets its own booking link, calendar color, prices display, form, payment options, days and
  times. The American group is privileged: it gets more availability (for example weekends).
- **Fixed time slots.** A day has a few fixed start times, for example **10:00 and 16:30**,
  Monday to Friday. Each slot takes one client.
- **She is one person.** Whatever is booked, by any group, blocks that time for everyone. The
  database already guarantees this: the `appointment_no_double_booking` exclusion constraint covers
  all appointments. Keep it.

Today a client does not choose a service: she books "Afro Braids with Miss Laura" at 10:00 or 16:30.
But the business will grow: kids' braids, a quick touch-up, a consultation. A short service could use
a free gap in the day that a full braiding appointment cannot. So the **service catalog stays**: it is
the single place where every service's name, description, duration and price live, so prices are never
duplicated or out of date across links and groups.

Reference: the public page today shows "Afro Braids with Miss Laura", a month calendar where only the
open weekdays are active, "TIME ZONE: WARSAW (GMT+01:00)", and two buttons, 10:00 and 16:30.

## 0. Design principles

1. **Groups are data, never code.** Nothing about "African" or "American" may appear in the code,
   migrations or tests as a special case. A third group tomorrow (students, VIP, a partner salon)
   must need **zero code changes**.
2. **One source of truth per fact.** A service's name, duration and price are stored once, in the
   catalog. Groups and links point at services; they never copy prices into free text. A group can
   set its own price for a service (an explicit override row), and that is the only other place a
   price may live.
3. **Rules inherit, most specific wins:**

```
Business settings  ->  Client group  ->  Booking link  ->  Date override
   (defaults)          (group rules)     (link tweaks)     (one day)
```

Every rule field on a group or a link is nullable: `null` means "inherit from the level above".
Put the resolution in one small pure domain class (for example
`EffectiveBookingRules.resolve(business, group, link)`) with unit tests. Never re-implement the
fallback in controllers or the frontend: the API returns resolved values for public pages, and both
raw and resolved values for the owner editors (so the UI can show "Inherited from group: 24 h").

"Privileged" is not a flag with hidden behaviour: a privileged group simply has more slots, more days,
lighter rules, all configured. An optional `priority` integer only orders groups in the panel.

## 1. Data model (new migration `V9__groups_links_and_slots.sql`)

Never edit old migrations. Do not delete existing data in this migration.

### Service catalog: the existing `service` table (stays, module `catalog`)

What she offers, independent of who books it: `name`, `description`, `duration_minutes`,
`price_cents`, `deposit_cents`, `currency`, `color`, `active`, `sort_order`. Add:

- `scheduling_mode`: `FIXED_SLOTS` (default) or `FLEXIBLE`.
  - `FIXED_SLOTS`: can only start at the group's fixed slot times (10:00, 16:30). Full braiding.
  - `FLEXIBLE`: can start at any grid time inside the group's open windows (see below) as long as it
    fits in a free gap. Short services that fill gaps.
- Its `slug` is no longer the public link (links have their own slugs now). Keep the column.

### `client_group` (new, module `catalog`)

- `id`, `name`, `slug` (unique), `color` (owner calendar), `description` (internal note),
  `priority` int, `active`, `sort_order`, `created_at`.
- Rules, all nullable = inherit from business settings:
  `show_prices` (false hides every price on that group's pages: prices agreed beforehand),
  `ask_agreed_price` (adds a required "Agreed price (PLN)" field),
  `questions` jsonb (`{ "id", "label", "type": "TEXT|LONG_TEXT|CHOICE|CHECKBOX", "required", "options" }`),
  `payment_modes` text[] (`ONLINE` = Stripe, already built; `MANUAL` = cash or bank transfer, the owner
  marks it paid; both = the client chooses), `min_notice_minutes`, `max_advance_days`,
  `cancellation_notice_hours`, `buffer_minutes`.

### `group_service` (new): which services a group can book, at what price

- `group_id`, `service_id`, `price_cents` nullable (null = catalog price), `deposit_cents` nullable,
  `sort_order`. Primary key (`group_id`, `service_id`).
- This is the price table: the public page lists the group's services with their effective price
  (when prices are shown). Change the catalog price and every group without an override follows.

### `booking_link` (new, module `catalog`): what she shares

- `id`, `group_id` not null, `name` (public title, e.g. "Afro Braids with Miss Laura"), `slug`
  (unique, the URL `/book/{slug}`), `description`, `listed` (shown on the `/book` index; group links
  are usually unlisted and shared only with that group), `active`, `sort_order`, `created_at`.
- Optional `service_ids` restriction via `booking_link_service` (`link_id`, `service_id`): when empty,
  the link offers all of the group's services. When it resolves to **one** service, the public page
  skips the service step and goes straight to the calendar (today's behaviour).
- The same nullable rule columns as the group, so one link can make an exception without a new group.
  Usually all null.

### Slots and open windows (module `scheduling`)

- `slot_template`: `group_id`, `day_of_week` (1 = Monday … 7 = Sunday), `start_time`. One row per
  fixed slot (e.g. Monday 10:00, Monday 16:30).
- `open_window`: `group_id`, `day_of_week`, `start_time`, `end_time`. Only used by `FLEXIBLE` services:
  the hours in which a short service may be placed in a free gap. A group with no windows offers no
  flexible times. Reuse the logic (and the no-overlap constraint) of `weekly_hours`.
- `slot_override`: `date`, `group_id` (nullable: null = every group), `closed` boolean,
  `start_times` time[] (when not closed, they replace that day's fixed slots for that group).
  Close one day, open a Saturday for one group, or move 16:30 to 15:00 on one date. A closed override
  also closes that day's open windows.
- `time_block` stays: a range blocked for **every** group. The owner UI calls it "Time off".

### Clients and appointments

- `client.group_id` nullable: set from the link of the client's first booking; the owner can change it.
- `appointment`: add `group_id` and `booking_link_id` (copied at booking time), `agreed_price_cents`
  nullable, `answers` jsonb (question id to `{ label, answer }`, label copied so history survives
  edits), `payment_mode` (`ONLINE` or `MANUAL`). Keep `service_id`, `service_name` and `price_cents`
  copies as today.

### Migrating existing data

Create one group "Default" (slug `default`, rules null) with every existing service in
`group_service`; create one unlisted `booking_link` per existing service, reusing the service's slug as
the link slug so links already shared keep working; turn each `weekly_hours` range start into a
`slot_template` row and each range into an `open_window` row for that group (best effort). Stop using
`weekly_hours` but keep the table until a later cleanup migration. The owner then renames "Default"
and creates the other groups from the panel.

## 2. Availability engine (rewrite; pure Java in `scheduling/domain`; tests first)

Input: one service (duration, mode), the group's slots, windows and overrides, time off, all
`CONFIRMED` / `AWAITING_PAYMENT` appointments of **every** group, resolved rules, `now`.

A candidate start time comes from:

- `FIXED_SLOTS`: the day's override for that group, else the all-groups override, else the group's
  `slot_template` for that weekday.
- `FLEXIBLE`: every grid step (`slot_interval_minutes`) inside the group's `open_window`s for that
  weekday, where the whole service fits inside the window (unless the day is closed by an override).

It is offered when **all** of these hold:

1. `[start, start + duration + buffer)` overlaps no time off and no existing appointment of any group
   (including that appointment's buffer).
2. It starts at least the effective `min_notice` after `now` and no later than the effective
   `max_advance` days ahead.
3. Times are wall-clock in Europe/Warsaw; DST days stay correct (use `ZonedDateTime`).

The engine receives resolved rules and plain data: it knows nothing about group names.

Unit tests: rule inheritance (null falls through, explicit false does not); effective price
(catalog vs group override); two fixed slots on a weekday; weekend closed for one group and open for
another; a slot taken by group A disappears for group B; a 6-hour braid at 10:00 leaves a 1-hour
flexible kids' service possible at 16:00 but not at 12:00; a flexible service that does not fit before
the window ends; closed-day and all-groups overrides; a moved time; time off over a date range; 24 h
notice; max advance; both DST changes; and a **third group** created in the test with its own
services, slots and rules, booked end to end, to prove nothing is hard-coded.

Owners still book at any custom time from the panel (no slot needed), choosing group, link and service.

## 3. API

- Public: `GET /api/public/links` (listed and active only); `GET /api/public/links/{slug}` (title,
  description, the link's services with duration and effective price **only when prices are shown**,
  `askAgreedPrice`, `questions`, `paymentModes`, `manualPaymentInstructions` when manual is allowed);
  `GET /api/public/availability?link={slug}&service={id}&from&to`;
  `POST /api/public/appointments` with `linkSlug`, `serviceId`, `startAt`, contact fields,
  `agreedPriceCents`, `answers`, `paymentMode`. Validate everything on the server against the resolved
  rules. Never send another group's prices, services or slots to a link's page.
- Owner: CRUD of the service catalog; CRUD of groups (with "Duplicate group") including their
  services and price overrides; CRUD of booking links; slot week and open windows per group (get and
  replace); slot overrides (list for a range, upsert, delete); time off; client group assignment.
  Remove or replace old endpoints the frontend no longer uses.

## 4. Frontend

Public (`/book/:slug`), keeping the current look:

- Title and description. If the link has several services: a service list (name, duration, price when
  shown) first; with one service, straight to the calendar.
- Month calendar: only days with free times for that service are active (dots as today).
- "Times shown in Poland time (Europe/Warsaw)" above the time buttons, e.g. 10:00 and 16:30.
- Form: name, phone, email, notes, the agreed price field if asked, the custom questions, and the
  payment choice if more than one mode. Manual payment shows the payment instructions on the
  confirmation.
- `/book` lists only `listed` links.

Owner panel navigation: Calendar, Appointments, **Services**, **Groups**, Availability, Clients, Settings.

- **Services** (catalog): name, description, duration, price, deposit, color, scheduling mode
  (Fixed slots / Flexible), active. Shows which groups use each service and their prices.
- **Groups**: list with color, links, clients, active toggle, "New group", "Duplicate". The group
  editor: Details (name, color, priority); Services (pick from the catalog, optional price and deposit
  override per service, shown as "Catalog price: 450 PLN" when inherited); Booking links (name, slug,
  Copy link, listed, active, optional service restriction); Form (agreed price, question builder);
  Payments; Rules. Every rule shows "Inherited: <value>" with "Reset to inherited".
- **Availability**: pick a group (color chips); Fixed slots as a week grid (each day lists its times,
  "+ Add time", remove, "Copy to other days"); Open windows for flexible services (same grid, ranges);
  date overrides on a small calendar (close the day or change its times, for this group or all
  groups); Time off.
- **Calendar**: appointments in their group's color, with a legend and a group filter. The detail
  shows group, link, service, agreed price, answers, payment mode and "Mark as paid" for manual
  payments.
- **Clients**: group badge, filter by group, change a client's group.
- **Settings**: the business-level defaults that groups inherit, and the manual payment instructions.

## 5. Her real setup (created in the panel, never in code or migrations)

Add a README section explaining how to set this up from the panel:

- Service "Afro Braids" (fixed slots, its real duration).
- Group "African" (red): prices hidden, agreed price asked, manual payment, Monday to Friday 10:00 and
  16:30; link "Afro Braids with Miss Laura", unlisted.
- Group "American" (green, higher priority): prices shown, online and manual payment, Monday to Friday
  10:00 and 16:30 plus weekend slots; its own unlisted link.

## 6. Done when

- Both Docker checks pass (`ModuleArchitectureTest` included) and the tests above exist.
- `grep -ri "african\|american" apps/` finds nothing outside the README and test display names.
- Booking 10:00 on Monday through one group's link removes Monday 10:00 from every other group.
- Changing a service's catalog price updates every group and link that does not override it.
- A third group can be created, given services, slots and rules, and booked, without touching code.
- Every changed screen works in light and dark mode, at 390 px and 1280 px.
- No secrets committed, no stack change. Commit in small steps.
