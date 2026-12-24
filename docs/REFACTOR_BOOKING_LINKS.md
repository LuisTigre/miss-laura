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
- **She is one person, today.** Whatever is booked, by any group, blocks that time for everyone.
  But this must not be hard-wired: if she grows into a team, one team may serve one group and another
  team another group, and then those groups must **not** block each other. See principle 4.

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
Business settings  ->  Client group  ->  Booking link  ->  Client         ->  Date override
   (defaults)          (group rules)     (link tweaks)     (one person)      (one day)
```

Every rule field on a group or a link is nullable: `null` means "inherit from the level above".
Put the resolution in one small pure domain class (for example
`EffectiveBookingRules.resolve(business, group, link, client)`, `client` optional) with unit tests. Never re-implement the
fallback in controllers or the frontend: the API returns resolved values for public pages, and both
raw and resolved values for the owner editors (so the UI can show "Inherited from group: 24 h").

"Privileged" is not a flag with hidden behaviour: a privileged group simply has more slots, more days,
lighter rules, all configured. An optional `priority` integer only orders groups in the panel.

4. **Who is busy is configuration, not code: calendars.** A **calendar** is a person or team that
   can only do one appointment at a time (today: one calendar, "Miss Laura"). Every client group is
   served by one calendar. **Occupancy is per calendar**: an appointment blocks that time only on its
   own calendar.
   - Today all groups point at the same calendar, so a booking through any group blocks every group
     (shared agenda).
   - Later she can create a second calendar ("Team B"), move a group onto it, and from then on that
     group's bookings and the other groups' bookings no longer block each other (independent agendas).
   - Moving groups between calendars, merging them back onto one calendar, or splitting them again is
     done in the panel, never in code. The panel must warn when a move would create overlaps with
     appointments already booked on the target calendar, and list them, before saving.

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

### `calendar` (new, module `scheduling`)

- `id`, `name` (e.g. "Miss Laura", "Team B"), `color`, `active`, `sort_order`, `created_at`.
- A person or team that takes one appointment at a time. Later it can get members (staff accounts);
  not now.

### `client_group` (new, module `catalog`)

- `id`, `name`, `slug` (unique), `color` (owner calendar), `description` (internal note),
  `priority` int, `active`, `sort_order`, `created_at`.
- `calendar_id` not null: the calendar that serves this group. Several groups may share one.
- Rules, all nullable = inherit from business settings:
  `show_prices` (false hides every price on that group's pages: prices agreed beforehand),
  `ask_agreed_price` (adds a required "Agreed price (PLN)" field),
  `survey_id` (references `survey`, see below; null = inherit, and an explicit "no survey" is allowed),
  `payment_modes` text[] (`ONLINE` = Stripe, already built; `MANUAL` = cash or bank transfer, the owner
  marks it paid; both = the client chooses), `min_notice_minutes`, `max_advance_days`,
  `cancellation_notice_hours`, `buffer_minutes`,
  `service_selection` (see below), `default_service_id` (references `service`),
  `time_only_duration_minutes`.

### Surveys (new, module `booking`): questions the client answers when booking

Reusable sets of questions she builds in the panel and attaches to the booking flow.

- `survey`: `id`, `name` (internal, e.g. "New client intake"), `intro` (text shown above the
  questions), `position` (`BEFORE_TIME`: right after the service step, before the calendar;
  `AFTER_TIME`: after the time is picked, before contact details; default `AFTER_TIME`), `active`,
  `created_at`.
- `survey_question`: `id`, `survey_id`, `label`, `help_text`, `type` (`SHORT_TEXT`, `LONG_TEXT`,
  `SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `YES_NO`, `NUMBER`, `DATE`), `options` jsonb (for choice types),
  `required`, `sort_order`, `active`.
  Optional simple condition: `show_if_question_id` + `show_if_answer` (show this question only when an
  earlier question has that answer, e.g. "Is this your first time?" = No, then "When was your last
  braids appointment?"). One level only; no complex logic.
- Which survey applies is a rule like the others: `survey_id` on business settings, group and link,
  resolved business -> group -> link. A link can turn the survey off for itself.
- Editing a survey never changes past answers (see `answers` below). Deleting a question with answers
  only deactivates it.
- Answers are stored on the appointment (`answers` jsonb: question id to `{ label, type, answer }`,
  label copied at booking time). Validate required questions, types, choices and conditions on the
  server.
- The agreed price field stays a separate built-in field (`ask_agreed_price`), not a survey question,
  because the app uses its value.

### Services done: attached after booking, used to find clients later

Clients often do not know which service they need; she and the client agree it in a conversation after
the booking. So the owner can record the service(s) on any appointment at any time, including after it
is completed, and that history is what she later uses to find clients for a campaign.

- `appointment_service` (new): `appointment_id`, `service_id`, `price_cents` (copied from the effective
  price at the moment it is attached, editable), `created_at`. Several services per appointment are
  allowed (e.g. braids + takedown). Keep `appointment.service_id` as the service chosen at booking time
  (nullable); the services done live in `appointment_service`.
- Attaching services to a future appointment updates its length to the sum of their durations only if
  she confirms, with the overlap warning; on a past or completed appointment it never touches the
  calendar.
- The appointment total becomes the agreed price if set, else the sum of the attached services.

Finding clients for a campaign (the sending itself is a later phase):

- Clients page filters: services done (any of / all of), group, last visit before/after a date,
  number of visits, and "has marketing consent". Results show the client, group, services done and last
  visit, and can be **exported as CSV** (name, phone, email, Instagram, group, services, last visit).
- Saved filters ("Segments"), e.g. "Knotless clients not seen in 3 months", with the live count.
- **Consent (EU / GDPR):** the booking form gets an unticked, optional checkbox "I'd like to hear about
  offers and news", stored on the client as `marketing_consent` with `marketing_consent_at`. The owner
  can record consent given in person. Segment exports for campaigns include only clients with consent;
  a normal client list export (for her own records) is allowed but is labelled as not for marketing.

### Emails after booking: welcome and self-cancel link

The confirmation email, reminder and the `/cancel/{token}` page already exist (`notifications`
module, `EmailComposer`). Adapt them to this model:

- **No service yet:** `TIME_ONLY` bookings have no service. Subjects and bodies must not print "null":
  use the booking link name instead (e.g. "Your appointment is confirmed: Afro Braids with Miss Laura,
  Mon 4 Jan, 10:00"). Same for SMS, Google Calendar events and the owner emails. Add a test.
- **Welcome:** the confirmation says hello by first name and, for a client's **first** booking, adds a
  short welcome paragraph. Both texts are editable per group, with inheritance (business -> group ->
  link): `confirmation_message` and `welcome_message` (plain text, simple placeholders `{firstName}`,
  `{date}`, `{time}`, `{linkName}`), shown with a preview in the group editor.
- **Cancel link:** keep the "Need to cancel?" link in the confirmation and reminder, and make it a
  clear button. The `/cancel/{token}` page shows the booking, the cancellation rule resolved for that
  group or link (e.g. "You can cancel up to 24 hours before"), and either a Cancel button or why it is
  too late with her contact details. After cancelling: the slot is freed on that calendar, the client
  gets the cancellation email, the owner gets notified, and it appears in the client's history.
- Show the group's manual payment instructions and the survey answers' summary in the confirmation
  when they apply. Include the agreed price when set; never show a price when the group hides prices.
- Real sending needs `RESEND_API_KEY` and a verified sending domain (`MAIL_FROM`); without them the app
  keeps working and logs the messages as skipped (already built). Do not change that behaviour.

#### Service selection: does the client choose a service?

`service_selection` (resolved business -> group -> link like every rule) is one of:

- `CLIENT_CHOOSES`: the public page lists the available services; the client picks one, then a time.
- `PRESET`: the client does not see services. The booking uses `default_service_id` (its duration,
  mode and price), even if the group offers other services.
- `TIME_ONLY`: the client only picks a time; **no service** is attached. The appointment occupies
  `time_only_duration_minutes` and uses the group's **fixed slots**. The owner can attach a service
  later from the appointment detail (price and duration then come from it; warn if the new duration
  overlaps the next appointment).

Business default: `TIME_ONLY` with `time_only_duration_minutes` = 360, which matches how she works today.
Validation: `PRESET` needs a `default_service_id` that the group offers; `TIME_ONLY` needs a duration.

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
  the link offers all of the group's services. With `CLIENT_CHOOSES` and only **one** service left,
  the page skips the service step.
- The same nullable rule columns as the group, so one link can make an exception without a new group.
  Usually all null.

#### Link access: expiry, revoking, regenerating, personal links

She shares links privately (WhatsApp, Instagram) and needs to control who can still use them.

- Columns on `booking_link`: `expires_at` nullable, `max_bookings` nullable (how many bookings the
  link accepts in total), `bookings_count`, `revoked_at` nullable, `client_id` nullable (a
  **personal link** for one client), `replaced_by_link_id` nullable, `note` (internal: "sent to
  Ama on WhatsApp").
- Slugs of group and personal links are **unguessable**: a readable part plus a random part
  (e.g. `afro-braids-k7p2xq`), generated by the server; she can still edit the readable part.
- A link is **usable** only if active, not revoked, not expired and under `max_bookings`. This is
  checked on the server for every public call of that link (page, availability, booking), not only
  in the UI.
- **Revoke**: the link stops working immediately for everyone who has it.
- **Regenerate**: creates a new link with the same group, services and rule overrides, revokes the old
  one, and records `replaced_by_link_id`. She copies the new link and sends it to whoever should keep
  access.
- **Personal link** ("Send a link to a client"): from a client page or a group, create a link tied to
  that client, with an optional expiry (presets: 24 h, 3 days, 7 days, custom) and an optional number
  of bookings (default 1). The booking form is prefilled with that client's details and the booking is
  attached to her client record. After its last allowed booking it stops working.
- **Disabling a client**: on a client page, "Block online booking" (`client.booking_blocked`) revokes
  her personal links and makes the server refuse bookings from her known phone or email through any
  link, with a neutral message ("Please contact Miss Laura to book"). The owner can still book her
  manually.
- A link that is revoked, expired, used up or unknown shows the same friendly page: "This booking link
  is no longer active. Please contact Miss Laura." with her contact details (no hint of which reason,
  and no list of other links). Return `404` from the public API in all those cases.
- Revoking or expiring a link never affects appointments already booked through it: their
  cancel links keep working.
- Owner UI: each link shows its status badge (Active, Expires in 2 days, Used 1 of 1, Revoked,
  Expired), with actions Copy, Regenerate, Revoke, Edit expiry; a "Show inactive links" toggle; and on
  a client page, her personal links and "Send a link".

#### Per-client customisation

Some clients get special treatment (a loyal client with no deposit, a negotiated price, longer
cancellation notice, extra slots). This is the "Client" level of the chain above.

- On `client`, the same nullable rule columns as groups and links: `deposit_cents`, `payment_modes`,
  `min_notice_minutes`, `max_advance_days`, `cancellation_notice_hours`, `show_prices`,
  `ask_agreed_price`, `survey_id`, `service_selection`, `default_service_id`. Null = inherit.
- `client_service_price` (`client_id`, `service_id`, `price_cents`, `deposit_cents`): her own price for
  a service; it wins over the group price, which wins over the catalog price.
- `client.group_id` (already above) decides which group's rules and slots she inherits.
- **When the client level applies:**
  - Always for **personal links** and for owner bookings: the client is known from the start, so
    availability, prices, form and payment use her rules.
  - **Never on group links.** A phone or email is not proof of who is booking: anyone who knows a
    client's number could otherwise get her price, skip her deposit or use her payment options. On a
    group link the booking always uses the group and link rules, prices and deposits. A phone or
    email match only attaches the booking to her existing client record (and the blocked-client check
    still applies). Availability is never widened because of a match either.
- **Extra slots for one client:** a personal link can carry its own `start_times` override per date
  (e.g. "Saturday 14:00 only for Ama"), still subject to the calendar's occupancy and time off.
- Owner UI: on the client page, a "Custom rules" section with the same inherited/override controls as
  groups ("Inherited from group African: 24 h"), her service prices, and her personal links.
- Tests: client price beats group price beats catalog price on her personal link and on owner
  bookings; a matched client on a group link gets the group's price, deposit, payment modes and
  cancellation rule, not hers, while the booking is still attached to her client record; an anonymous visitor never sees client-only slots; a personal link
  with an extra Saturday slot offers it only to that client and still respects occupancy.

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
- `time_block` stays, plus `calendar_id` nullable: null = the whole business is closed (every
  calendar); set = only that calendar is off (one team on holiday). The owner UI calls it "Time off".

### Clients and appointments

- `client.group_id` nullable: set from the link of the client's first booking; the owner can change it.
- `appointment`: make `service_id` and `service_name` nullable (a `TIME_ONLY` booking has no service
  until the owner attaches one). Add `calendar_id` not null (copied from the group at booking time; owner bookings
  pick it), `group_id` and `booking_link_id` (copied at booking time), `agreed_price_cents`
  nullable, `answers` jsonb (question id to `{ label, answer }`, label copied so history survives
  edits), `payment_mode` (`ONLINE` or `MANUAL`). Keep `service_id`, `service_name` and `price_cents`
  copies as today.

### The double-booking guard becomes per calendar

Replace `appointment_no_double_booking` in V9 with the same exclusion constraint **plus**
`calendar_id WITH =`: `EXCLUDE USING gist (calendar_id WITH =, tstzrange(start_at, guard_end_at) WITH &&)`
for the same statuses as today. The application check inside the booking transaction must use the
same rule. Two appointments at the same time are allowed only on different calendars.

### Migrating existing data

Create one calendar "Miss Laura" and set every existing appointment's `calendar_id` to it. Create one group "Default" (slug `default`, rules null) with every existing service in
`group_service`; create one unlisted `booking_link` per existing service, reusing the service's slug as
the link slug so links already shared keep working; turn each `weekly_hours` range start into a
`slot_template` row and each range into an `open_window` row for that group (best effort). Stop using
`weekly_hours` but keep the table until a later cleanup migration. The owner then renames "Default"
and creates the other groups from the panel.

### Loyalty program (points), built **after** everything above works

Configurable, off by default, no hard-coded numbers.

- `loyalty_settings` (business level, overridable per group like other rules): `enabled`,
  `earn_mode` (`PER_VISIT`: N points per completed appointment; `PER_AMOUNT`: N points per 1 PLN of
  the appointment total), `earn_rate`, `points_expire_after_months` nullable, `welcome_points`
  (on the first completed visit), `birthday_points` nullable (needs a birthday field on the client).
  A group can set a multiplier (e.g. privileged group earns x1.5) or opt out.
- `loyalty_reward` (catalog of rewards she defines): `name` (e.g. "50 PLN off", "Free takedown"),
  `points_cost`, `type` (`DISCOUNT_AMOUNT`, `DISCOUNT_PERCENT`, `FREE_SERVICE` with `service_id`),
  `value`, `active`.
- `loyalty_ledger` (append-only, the balance is the sum): `client_id`, `points` (+/-), `reason`
  (`EARNED`, `WELCOME`, `BIRTHDAY`, `REDEEMED`, `EXPIRED`, `MANUAL_ADJUSTMENT`, `REVERSED`),
  `appointment_id` nullable, `reward_id` nullable, `note`, `created_at`, `created_by`.
- Points are earned only when the owner marks an appointment **Completed** (never at booking), and are
  reversed automatically if she changes it back or marks it no-show. Expiry runs in a daily job.
- Redeeming: in the appointment detail, "Use reward" lists the rewards the client can afford; it
  applies the discount or free service to that appointment's total and writes a `REDEEMED` entry.
  Undoing it writes a reversing entry. Never edit or delete ledger rows.
- Client side: the confirmation and reminder emails show the current balance and the next reward
  ("You have 120 points: 30 more for 50 PLN off"); personal links show it too. No client accounts needed.
- Owner UI: Settings > Loyalty (rules and rewards); client page: balance, history and "Adjust points";
  Clients filter by points balance (useful for campaigns, respecting marketing consent).
- Tests: per-visit and per-amount earning, group multiplier and opt-out, reversal on un-complete and
  no-show, expiry, redeeming more than the balance is refused, ledger sum equals balance.

## 2. Availability engine (rewrite; pure Java in `scheduling/domain`; tests first)

Input: what is being booked, as a duration and a mode: the chosen or preset service, or for
`TIME_ONLY` the `time_only_duration_minutes` with `FIXED_SLOTS` mode; the group's slots, windows and overrides, the time off of the
whole business and of the group's calendar, all `CONFIRMED` / `AWAITING_PAYMENT` appointments **on the
group's calendar** (whatever group they came from), resolved rules, `now`.

A candidate start time comes from:

- `FIXED_SLOTS`: the day's override for that group, else the all-groups override, else the group's
  `slot_template` for that weekday.
- `FLEXIBLE`: every grid step (`slot_interval_minutes`) inside the group's `open_window`s for that
  weekday, where the whole service fits inside the window (unless the day is closed by an override).

It is offered when **all** of these hold:

1. `[start, start + duration + buffer)` overlaps no applicable time off and no existing appointment
   on the same calendar (including that appointment's buffer).
2. It starts at least the effective `min_notice` after `now` and no later than the effective
   `max_advance` days ahead.
3. Times are wall-clock in Europe/Warsaw; DST days stay correct (use `ZonedDateTime`).

The engine receives resolved rules and plain data: it knows nothing about group names.

Unit tests: rule inheritance (null falls through, explicit false does not); link access (revoked,
expired, used up, regenerated: old refused and new accepted, personal link prefilled and stopping
after its last booking, blocked client refused on any link, existing bookings of a revoked link still
cancellable, same 404 for every inactive reason); attaching services to a
completed appointment (no calendar change) and to a future one (length change only when confirmed);
segment filters (services any/all, last visit, consent) and that a campaign export leaves out clients
without consent; survey resolution
(business, group, link, link turning it off) and answer validation (required, choice not in the
options, a conditional question that must be answered only when shown, an edited survey not changing
old answers); the three service
selection modes (choose, preset, time only) including a group set to time only with a link that
overrides it to client chooses; effective price
(catalog vs group override); two fixed slots on a weekday; weekend closed for one group and open for
another; groups A and B on the same calendar: a slot taken by A disappears for B; groups A and B on
**different** calendars: A's booking leaves B's slot free; moving B back onto A's calendar makes them
block each other again; calendar-only time off vs whole-business time off; a 6-hour braid at 10:00 leaves a 1-hour
flexible kids' service possible at 16:00 but not at 12:00; a flexible service that does not fit before
the window ends; closed-day and all-groups overrides; a moved time; time off over a date range; 24 h
notice; max advance; both DST changes; and a **third group** created in the test with its own
services, slots and rules, booked end to end, to prove nothing is hard-coded.

Owners still book at any custom time from the panel (no slot needed), choosing group, link and service.

## 3. API

- Public: `GET /api/public/links` (listed and active only); `GET /api/public/links/{slug}` (title,
  description, the link's services with duration and effective price **only when prices are shown**,
  `askAgreedPrice`, the resolved `survey` (intro, position, active questions with conditions),
  `paymentModes`, `manualPaymentInstructions` when manual is allowed);
  `serviceSelection`; `GET /api/public/availability?link={slug}&service={id}&from&to` (`service` only
  with `CLIENT_CHOOSES`, ignored otherwise); `POST /api/public/appointments` with `linkSlug`,
  `serviceId` (only with `CLIENT_CHOOSES`), `startAt`, contact fields,
  `agreedPriceCents`, `answers`, `paymentMode`. Validate everything on the server against the resolved
  rules. Never send another group's prices, services or slots to a link's page.
- Owner: CRUD of calendars (with the overlap check before moving a group to another calendar);
  CRUD of the service catalog; CRUD of groups (with "Duplicate group") including their
  services and price overrides; CRUD of booking links; slot week and open windows per group (get and
  replace); slot overrides (list for a range, upsert, delete); time off; client group assignment.
  Remove or replace old endpoints the frontend no longer uses.

## 4. Frontend

Public (`/book/:slug`), keeping the current look:

- Title and description. With `CLIENT_CHOOSES`: a service list (name, duration, price when shown)
  first. With `PRESET` or `TIME_ONLY`: straight to the calendar (today's behaviour).
- Month calendar: only days with free times for that service are active (dots as today).
- "Times shown in Poland time (Europe/Warsaw)" above the time buttons, e.g. 10:00 and 16:30.
- Survey step when one applies: its intro and questions, at its position (before or after the
  calendar), one question per row, conditional questions appearing as the client answers, a progress
  hint on phones; required questions block "Continue" with a clear message.
- Form: name, phone, email, notes, the agreed price field if asked, and the
  payment choice if more than one mode. Manual payment shows the payment instructions on the
  confirmation.
- `/book` lists only `listed` links.

Owner panel navigation: Calendar, Appointments, **Services**, **Groups**, Availability, **Clients**,
Settings.

**Clients** is the customer relationship area (no "CRM" jargon in the UI). It has three tabs:

- **Clients**: the list, filters and each client's page (details, group, custom rules, personal links,
  bookings, services done, survey answers, consent, points).
- **Campaigns**: saved segments with live counts and the CSV export (consent-aware). Sending
  campaigns from the app is a later phase; leave room for it in this tab.
- **Loyalty**: balances, recent points activity and a link to the loyalty settings (rules and rewards).
  Hidden while the program is disabled.

- **Settings > Calendars**: list of calendars (today just "Miss Laura"), add, rename, archive. Each
  shows the groups it serves. Explain in one line: "Groups on the same calendar share one agenda: a
  booking in one blocks the others." Groups pick their calendar in the group editor (Details).

- **Services** (catalog): name, description, duration, price, deposit, color, scheduling mode
  (Fixed slots / Flexible), active. Shows which groups use each service and their prices.
- **Groups**: list with color, links, clients, active toggle, "New group", "Duplicate". The group
  editor: Details (name, color, priority); Services (pick from the catalog, optional price and deposit
  override per service, shown as "Catalog price: 450 PLN" when inherited); Booking links (name, slug,
  Copy link, listed, active, optional service restriction); Form (agreed price toggle, and which survey
  applies, with "Inherited" / a survey / "No survey");
  Payments; Rules; **Booking flow**: "Clients choose a service" / "Always book this service" (pick it) /
  "Clients only pick a time" (with the appointment length). Links have the same setting as an
  override. Every rule shows "Inherited: <value>" with "Reset to inherited".
- **Availability**: pick a group (color chips); Fixed slots as a week grid (each day lists its times,
  "+ Add time", remove, "Copy to other days"); Open windows for flexible services (same grid, ranges);
  date overrides on a small calendar (close the day or change its times, for this group or all
  groups); Time off.
- **Calendar**: appointments in their group's color, with a legend, a group filter and, when there is
  more than one calendar, a calendar filter (or side-by-side columns per calendar in day view). The detail
  shows group, link, the service chosen at booking (or "No service"), the **services done** with
  "Add service" (pick from the group's services; price prefilled, editable; remove), the total, agreed price, answers, payment mode and "Mark as paid" for manual
  payments.
- **Clients**: group badge, filter by group, change a client's group.
- **Settings**: the business-level defaults that groups inherit, and the manual payment instructions.
- **Surveys** (in Settings, or its own page under Groups): list of surveys, where each is used, "New
  survey" and "Duplicate". The builder: intro, position, and questions you can add, edit, reorder
  (drag or arrows), mark required, give options to, and make conditional; a live preview of how the
  client sees it on a phone.
- **Clients**: the client page shows the survey answers of each of her bookings, the services she has
  had (with dates), her marketing consent, and the filters, segments and CSV export described above.

## 5. Her real setup (created in the panel, never in code or migrations)

Add a README section explaining how to set this up from the panel:

- Service "Afro Braids" (fixed slots, its real duration).
- Calendar "Miss Laura" serving both groups (shared agenda).
- Both groups: booking flow "Clients only pick a time" (as on Acuity today).
- Group "African" (red): prices hidden, agreed price asked, manual payment, Monday to Friday 10:00 and
  16:30; link "Afro Braids with Miss Laura", unlisted.
- Group "American" (green, higher priority): prices shown, online and manual payment, Monday to Friday
  10:00 and 16:30 plus weekend slots; its own unlisted link.

## 6. Done when

- Both Docker checks pass (`ModuleArchitectureTest` included) and the tests above exist.
- `grep -ri "african\|american" apps/` finds nothing outside the README and test display names.
- With one calendar, booking 10:00 on Monday through one group's link removes Monday 10:00 from every
  other group. After moving a group to a second calendar, it no longer does, without code changes.
- Changing a service's catalog price updates every group and link that does not override it.
- A third group can be created, given services, slots and rules, and booked, without touching code.
- Every changed screen works in light and dark mode, at 390 px and 1280 px.
- No secrets committed, no stack change. Commit in small steps.

## 7. Build order (one part at a time, each finished, tested and committed before the next)

1. **Core**: calendars, client groups, booking links (with access: expiry, revoke, regenerate,
   personal links, blocked clients), service catalog with `group_service`, service selection modes,
   fixed slots, open windows, overrides, time off per calendar, the rule resolver including the client
   level, the rewritten availability engine, the per-calendar double-booking guard, the data migration,
   public booking page and the owner screens for these.
2. **Booking content**: surveys, agreed price, payment modes and manual payment instructions,
   per-client prices, emails under the new model (welcome texts, no "null" service, cancel button).
3. **Clients area**: first, the fix to Part 2 in section 1 "When the client level applies": client
   rules, prices and deposits apply only on her personal links and on owner bookings, never on group
   links after a phone or email match (update the code, the tests and the README line about client
   prices). Then: services done per appointment, the Clients / Campaigns tabs, segments, CSV export,
   marketing consent.
4. **Loyalty**: the points program and the Loyalty tab.

At the end of each part: both Docker checks green, a short summary of what changed, and the list of
anything in this document that was left out or done differently, and why.

