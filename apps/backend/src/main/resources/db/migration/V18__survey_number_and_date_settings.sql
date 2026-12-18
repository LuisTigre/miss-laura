-- A Number question can limit the answer to a range, and a Date question can ask for a date, a time, or both.
-- All three are optional: existing questions keep working as before (any number, date only).
ALTER TABLE booking.survey_question
    ADD COLUMN number_min numeric(15, 2),
    ADD COLUMN number_max numeric(15, 2),
    ADD COLUMN date_mode  varchar(16)
        CHECK (date_mode IS NULL OR date_mode IN ('DATE', 'TIME', 'DATE_TIME'));
