# Refactor: client groups, booking links and fixed time slots

This brief changes how availability works. Read it together with `docs/PRODUCT_SPEC.md`: everything
there still applies (stack, modules, Docker checks, Personal Finance design references, light and
dark parity, English UI) **except** where this document replaces it.

## Why

Miss Laura does not sell a menu of services with durations. She works like her current Acuity setup:

- She serves **different groups of clients** (today: African clients and American clients). Each
  group gets its own booking link, calendar color, prices display, form, payment options, days and
  times. The American group is privileged: it gets more availability (for example weekends).
- **Fixed time slots, not computed times.** A day has a few fixed start times, for example
  **10:00 and 16:30**, Monday to Friday. Each slot takes one client.
- **She is one person.** A slot booked by any group is taken for every group. The database already
  guarantees this: the `appointment_no_double_booking` exclusion constraint covers all appointments.
  Keep it.

Reference: the public page today shows "Afro Braids with Miss Laura", a month calendar where only the
open weekdays are active, "TIME ZONE: WARSAW (GMT+01:00)", and two buttons, 10:00 and 16:30.

## 0. Design principle: groups are data, never code

**Nothing about "African" or "American" may appear in the code, migrations or tests as a special
case.** Groups are rows the owner creates, edits, duplicates and archives in the panel. A third group
tomorrow (students, VIP, a partner salon) must need **zero code changes**.

Settings resolve through one inheritance chain, most specific wins:

```
Business settings  ->  Client group  ->  Booking link  ->  Date override
   (defaults)          (group rules)     (link tweaks)     (one day)
```

Every rule field on a group or a link is nullable: `null` means "inherit from the level above".
Put this resolution in one place (a small pure class in the domain, for example
`EffectiveBookingRules.resolve(business, group, link)`) and unit-test it. Never re-implement the
fallback logic in controllers or the frontend; the API returns already-resolved values for public
pages, and both the raw and the resolved values for the owner editor (so the UI can show
"Inherited from group: 24 h").

"Privileged" is not a flag with hidden behaviour: a privileged group simply has more slots, more days,
shorter notice or other rules, all configured. An optional `priority` integer exists only to order
groups in the panel and to decide which group's color wins where a choice is needed.

## 1. Data model (new migration `V9__client_groups_and_slots.sql`)

Never edit old migrations. Do not delete existing data in this migration.

### `client_group` (new, in the `catalog` module)

- `id`, `name`, `slug` (unique), `color` (hex, used on the owner calendar), `description` (internal
  note), `priority` int, `active`, `sort_order`, `created_at`.
- Rules, all nullable = inherit from business settings:
  - `show_prices` boolean: false hides every price on that group's public pages (variable or
    pre-negotiated prices).
  - `price_table` jsonb: rows `{ "label": "...", "priceCents": 0 }` shown when prices are shown.
  - `ask_agreed_price` boolean: adds a required "Agreed price (PLN)" field to the form.
  - `questions` jsonb: custom form questions,
    `{ "id": "...", "label": "...", "type": "TEXT|LONG_TEXT|CHOICE|CHECKBOX", "required": true, "options": [] }`.
  - `payment_modes` text[]: any of `ONLINE` (Stripe, already built) and `MANUAL` (cash or bank
    transfer; the owner marks it paid). If both, the client chooses.
  - `deposit_cents`, `min_notice_minutes`, `max_advance_days`, `cancellation_notice_hours`,
    `buffer_minutes`.
- Add the same rule columns to `business_settings` where missing, as non-null defaults
  (`show_prices` true, `payment_modes` `{MANUAL}`, `min_notice_minutes` 1440, etc.), plus
  `manual_payment_instructions` text.

### Booking links: the existing `service` table

Keep the table and the `catalog` module (renaming is not worth the risk) but call it a
**booking link** in the API and in all UI text. Add:

- `group_id` uuid not null references `client_group` (every link belongs to exactly one group; a
  group may have several links, for example one per hairstyle, if she ever wants that).
- `listed` boolean default false: shown on the `/book` index page. Group links are usually unlisted:
  she shares each link only with its group.
- The same nullable rule columns as the group (`show_prices`, `price_table`, `ask_agreed_price`,
  `questions`, `payment_modes`, `deposit_cents`, notice and advance), so a single link can make an
  exception without creating a new group. Usually all null.
- `duration_minutes` stays, with a new meaning: how long an appointment occupies the calendar (to
  draw it and for the overlap guard). It no longer generates times.

### Slots

- `slot_template`: `group_id`, `day_of_week` (1 = Monday … 7 = Sunday), `start_time`. One row per
  slot. Slots belong to the **group**, so all links of a group share its week.
- `slot_override`: `date`, `group_id` (nullable: null = every group), `closed` boolean,
  `start_times` time[] (when not closed, they replace that day's template slots for that group).
  Lets her close one day, open a Saturday for one group, or move 16:30 to 15:00 on one date.
- `time_block` stays: a range blocked for **every** group. The owner UI calls it "Time off".

### Clients and appointments

- `client.group_id` nullable: set from the link of the client's first booking; the owner can change
  it. Show it on the client page and allow filtering clients by group.
- `appointment`: add `group_id` (copied at booking time, so history survives a link moving group),
  `agreed_price_cents` nullable, `answers` jsonb (question id to `{ label, answer }`, the label copied
  so history survives edits), `payment_mode` (`ONLINE` or `MANUAL`).

### Migrating existing data

Create one group named "Default" (slug `default`, all rules null), attach every existing service to
it, and turn each `weekly_hours` range start into a `slot_template` row for that group (best effort).
Stop using `weekly_hours` but keep the table until a later cleanup migration. The owner then renames
"Default" and creates the other groups from the panel.

## 2. Availability engine (rewrite; pure Java in `scheduling/domain`; tests first)

For a booking link (and so its group) and a date range, a slot (date, start time) is offered when
**all** of these hold:

1. Its start time comes from the day's `slot_override` for that group, else the all-groups override
   for that day, else the group's `slot_template` for that weekday. A closed override means no slots.
2. `[start, start + duration)` does not overlap any time block.
3. It does not overlap any `CONFIRMED` or `AWAITING_PAYMENT` appointment **of any group**
   (including the buffer, as today).
4. It starts at least the effective `min_notice` after `now` and no later than the effective
   `max_advance` days ahead.
5. Times are wall-clock in Europe/Warsaw; DST days must still be correct (use `ZonedDateTime`).

The engine receives already-resolved rules and plain data: it knows nothing about group names.

Unit tests: rule inheritance (business -> group -> link, null falls through, explicit false does not);
two fixed slots on a weekday; weekend closed for one group and open for another; a slot taken by
group A disappears for group B; a closed-day override for one group; an all-groups override; a moved
time; time off over a date range; 24 h notice; max advance; both DST changes; and a test that creates
a **third group** with its own slots and rules and books through it, to prove nothing is hard-coded.

Owners still book at any custom time from the panel (no slot needed), and choose the group/link.

## 3. API

- Public: `GET /api/public/links` (listed and active only), `GET /api/public/links/{slug}` (resolved
  rules: `showPrices`, `priceTable` only when shown, `askAgreedPrice`, `questions`, `paymentModes`,
  `manualPaymentInstructions` when manual is allowed), `GET /api/public/availability?link={slug}&from&to`,
  `POST /api/public/appointments` with `linkSlug`, `startAt`, contact fields, `agreedPriceCents`,
  `answers`, `paymentMode`. Validate required questions, the agreed price and the payment mode on the
  server against the resolved rules. Never send another group's prices or slots to a link's page.
- Owner: CRUD of groups (with "duplicate group"), CRUD of booking links, the slot week per group
  (get and replace), slot overrides (list for a range, upsert, delete), time off as today, and client
  group assignment. Remove or replace old endpoints the frontend no longer uses.

## 4. Frontend

Public (`/book/:slug`), keeping the current look:

- Title and description; the price table only when shown.
- Month calendar: only days with free slots are active (dots as today).
- "Times shown in Poland time (Europe/Warsaw)" above the slot buttons, e.g. 10:00 and 16:30.
- Form: name, phone, email, notes, the agreed price field if asked, the custom questions, and the
  payment choice if more than one mode. Manual payment shows the payment instructions on the
  confirmation.
- `/book` lists only `listed` links.

Owner panel (replace "Services" in the navigation with "Groups"):

- **Groups**: list with color, number of links and clients, active toggle, "New group" and
  "Duplicate". The group editor has sections: Details (name, color, priority), Booking links (the
  group's links with Copy link, listed and active toggles), Prices, Form (agreed price and the
  question builder), Payments, Rules. Every rule shows "Inherited: <value>" until she overrides it,
  with a "Reset to inherited" action.
- **Availability**: pick a group (color chips), then a week grid where each day lists its slot times
  with "+ Add time", remove, and "Copy to other days"; below it, date overrides on a small calendar
  (close the day or change its times, for this group or all groups); and Time off.
- **Calendar**: appointments in their group's color; a legend of groups; filter by group. The detail
  shows group, agreed price, answers, payment mode and "Mark as paid" for manual payments.
- **Clients**: group badge, filter by group, change a client's group.
- **Settings**: the business-level defaults that groups inherit, and the manual payment instructions.

## 5. Her real setup (created in the panel, never in code or migrations)

Add a README section explaining how to set this up from the panel:

- Group "African" (red): prices hidden, agreed price asked, manual payment, Monday to Friday 10:00 and
  16:30, one unlisted link "Afro Braids with Miss Laura".
- Group "American" (green, higher priority): price table shown, online and manual payment, Monday to
  Friday 10:00 and 16:30 plus weekend slots, one unlisted link.

## 6. Done when

- Both Docker checks pass (`ModuleArchitectureTest` included) and the tests above exist.
- `grep -ri "african\|american" apps/` finds nothing outside the README and test display names.
- Booking 10:00 on Monday through one group's link removes Monday 10:00 from every other group.
- A third group can be created, given slots and rules, and booked, without touching code.
- Every changed screen works in light and dark mode, at 390 px and 1280 px.
- No secrets committed, no stack change. Commit in small steps.
