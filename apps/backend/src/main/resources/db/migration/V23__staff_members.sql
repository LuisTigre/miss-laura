-- Staff members: a business can serve several clients at once, one per free staff member. A business without staff
-- members works as before (one person).
CREATE TABLE booking.staff_member (
    id           uuid PRIMARY KEY,
    tenant_id    uuid         NOT NULL REFERENCES booking.tenant (id) ON DELETE CASCADE,
    name         varchar(80)  NOT NULL,
    color        varchar(7)   NOT NULL,
    active       boolean      NOT NULL DEFAULT true,
    sort_order   integer      NOT NULL DEFAULT 0,
    all_services boolean      NOT NULL DEFAULT true,
    created_at   timestamptz  NOT NULL
);
CREATE INDEX staff_member_tenant_idx ON booking.staff_member (tenant_id);

-- The services a staff member does, when not all of them.
CREATE TABLE booking.staff_service (
    tenant_id  uuid NOT NULL REFERENCES booking.tenant (id) ON DELETE CASCADE,
    staff_id   uuid NOT NULL REFERENCES booking.staff_member (id) ON DELETE CASCADE,
    service_id uuid NOT NULL REFERENCES booking.service (id) ON DELETE CASCADE,
    PRIMARY KEY (staff_id, service_id)
);

-- A staff member's own weekly hours. None means they follow the business's hours.
CREATE TABLE booking.staff_hours (
    id          uuid PRIMARY KEY,
    tenant_id   uuid     NOT NULL REFERENCES booking.tenant (id) ON DELETE CASCADE,
    staff_id    uuid     NOT NULL REFERENCES booking.staff_member (id) ON DELETE CASCADE,
    day_of_week smallint NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time  time     NOT NULL,
    end_time    time     NOT NULL CHECK (end_time > start_time)
);
CREATE INDEX staff_hours_staff_idx ON booking.staff_hours (staff_id);

-- Who does the appointment. Null for older appointments and for businesses without staff members.
ALTER TABLE booking.appointment ADD COLUMN staff_id uuid REFERENCES booking.staff_member (id) ON DELETE SET NULL;
ALTER TABLE booking.appointment ADD COLUMN staff_name varchar(80);

-- The double-booking guard is now per staff member: two appointments at the same time on one calendar are allowed
-- only for different staff members. Appointments without one share a single lane, which is the old rule.
ALTER TABLE booking.appointment DROP CONSTRAINT appointment_no_double_booking;
ALTER TABLE booking.appointment ADD CONSTRAINT appointment_no_double_booking EXCLUDE USING gist (
    calendar_id WITH =,
    (coalesce(staff_id, '00000000-0000-0000-0000-000000000000'::uuid)) WITH =,
    tstzrange(start_at, guard_end_at) WITH &&
) WHERE (status IN ('CONFIRMED', 'AWAITING_PAYMENT'));

-- How a flow picks the staff member: the client chooses, one is assigned automatically, or it is always the same one.
-- Null on a link means it follows its group; null on a group means automatic.
ALTER TABLE booking.client_group ADD COLUMN staff_choice varchar(16);
ALTER TABLE booking.client_group ADD COLUMN staff_id uuid REFERENCES booking.staff_member (id) ON DELETE SET NULL;
ALTER TABLE booking.booking_link ADD COLUMN staff_choice varchar(16);
ALTER TABLE booking.booking_link ADD COLUMN staff_id uuid REFERENCES booking.staff_member (id) ON DELETE SET NULL;
