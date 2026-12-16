BEGIN;

-- 1. Slett den gamle, tomme tabellen
DROP TABLE siste_oppfolging_hendelse_dialog;

-- 2. Opprett den nye tabellen med samme navn basert på en annen tabell
CREATE TABLE siste_oppfolging_hendelse_dialog
(
    aktor_id           TEXT PRIMARY KEY,
    veileder_dialog_id TEXT NOT NULL,
    veileder_dialog_tidspunkt TEXT NOT NULL,
    bruker_dialog_id   TEXT NOT NULL,
    bruker_dialog_tidspunkt TEXT NOT NULL,
    kafka_key          TEXT NOT NULL,
    kafka_offset       BIGINT NOT NULL,
    kafka_partition    INT NOT NULL,
    rad_sist_endret    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    rad_opprettet      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMIT;