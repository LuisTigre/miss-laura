-- A business asking to join the platform, from the public page. The admin turns it into a business and an invitation.
create table signup_request (
    id uuid primary key,
    name varchar(120) not null,
    business_name varchar(160) not null,
    business_type varchar(40) not null,
    email varchar(255) not null,
    phone varchar(40),
    language varchar(2) not null,
    message varchar(1000),
    status varchar(16) not null,
    tenant_id uuid,
    created_at timestamptz not null,
    handled_at timestamptz
);
create index signup_request_status_idx on signup_request (status, created_at);
