-- Client descriptions live in their own table; a client points at one through the optional client_description_id.
CREATE TABLE booking.client_description (
    client_description_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    description           text NOT NULL
);

ALTER TABLE booking.client
    ADD COLUMN client_description_id uuid REFERENCES booking.client_description (client_description_id);

CREATE INDEX client_client_description_idx ON booking.client (client_description_id);
