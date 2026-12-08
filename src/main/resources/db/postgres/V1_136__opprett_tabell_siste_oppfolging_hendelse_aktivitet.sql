CREATE TABLE siste_oppfolging_hendelse_aktivitet
(
    aktivitet_id       TEXT PRIMARY KEY,
    aktor_id           TEXT NOT NULL,
    tidspunkt          TEXT NOT NULL,
    hendelses_type     TEXT NOT NULL,
    payload_json       JSONB NOT NULL,
    kafka_key          TEXT NOT NULL,
    kafka_offset       BIGINT NOT NULL,
    kafka_partition    INT NOT NULL,
    rad_sist_endret    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    rad_opprettet      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX siste_oppfolging_hendelse_aktivitet_aktor_id_idx
    ON siste_oppfolging_hendelse_aktivitet (aktor_id);