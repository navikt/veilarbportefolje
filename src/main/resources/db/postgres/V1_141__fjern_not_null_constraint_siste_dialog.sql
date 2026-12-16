ALTER TABLE siste_oppfolging_hendelse_dialog ALTER COLUMN veileder_dialog_id DROP NOT NULL;

ALTER TABLE siste_oppfolging_hendelse_dialog ALTER COLUMN veileder_dialog_tidspunkt DROP NOT NULL;

ALTER TABLE siste_oppfolging_hendelse_dialog ALTER COLUMN bruker_dialog_id DROP NOT NULL;

ALTER TABLE siste_oppfolging_hendelse_dialog ALTER COLUMN bruker_dialog_tidspunkt DROP NOT NULL;