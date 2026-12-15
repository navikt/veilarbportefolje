alter table siste_oppfolging_hendelse_dialog drop CONSTRAINT siste_oppfolging_hendelse_dialog_pkey;

alter table siste_oppfolging_hendelse_dialog drop column dialog_id;

alter table siste_oppfolging_hendelse_dialog drop column tidspunkt;

alter table siste_oppfolging_hendelse_dialog drop column hendelses_type;

alter table siste_oppfolging_hendelse_dialog add column bruker_dialog_id TEXT;

alter table siste_oppfolging_hendelse_dialog add column bruker_dialog_tidspunkt TEXT;

alter table siste_oppfolging_hendelse_dialog add column veileder_dialog_id TEXT;

alter table siste_oppfolging_hendelse_dialog add column veileder_dialog_tidspunkt TEXT;

alter table siste_oppfolging_hendelse_dialog add CONSTRAINT siste_oppfolging_hendelse_dialog_pkey PRIMARY KEY (aktor_id);

drop index if exists siste_oppfolging_hendelse_dialog_aktor_id_idx;