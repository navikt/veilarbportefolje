package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.database.PostgresTable.SISTE_OPPFOLGING_HENDELSE_DIALOG.*
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.util.SecureLog.secureLog
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
class SisteDialogRepository(private val db: JdbcTemplate) {

    @Transactional
    fun oppdaterSisteDialog(
        aktorId: AktorId,
        sisteDialogMeldingDTO: SisteDialogMeldingDTO,
        metadata: KafkaRecordMetadata,
    ) {
        //Tabellen skal kun inneholde brukerens siste dialoger.
        //Eksisterende dialoger derfor slettes før nye lagres, for å unngå utdaterte data.
        slettSisteDialog(aktorId)

        secureLog.info("Lagrer ny siste dialog hendelse for aktor_id: {}", aktorId.get())
        if(sisteDialogMeldingDTO.sisteMeldingVeileder?.dialogId != null || sisteDialogMeldingDTO.sisteMeldingBruker?.dialogId != null) {
            db.update(
                """
                    INSERT INTO $TABLE_NAME (
                        $AKTOR_ID,
                        $VEILEDER_DIALOG_ID,
                       $VEILEDER_DIALOG_TIDSPUNKT,
                       $BRUKER_DIALOG_ID,
                       $BRUKER_DIALOG_TIDSPUNKT,
                       $KAFKA_KEY,
                       $KAFKA_OFFSET,
                       $KAFKA_PARTITION,
                       $RAD_OPPRETTET,
                       $RAD_SIST_ENDRET
                   ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
               """.trimIndent(),
                aktorId.get(),
                sisteDialogMeldingDTO.sisteMeldingVeileder?.dialogId,
                sisteDialogMeldingDTO.sisteMeldingVeileder?.tidspunkt,
                sisteDialogMeldingDTO.sisteMeldingBruker?.dialogId,
                sisteDialogMeldingDTO.sisteMeldingBruker?.tidspunkt,
                aktorId.get(),
                metadata.offset,
                metadata.partition,
            )
        }
    }

    fun slettSisteDialog(aktorId: AktorId) {
        secureLog.info("Sletter siste dialog for aktor_id: {}, siden bruker har fått ny dialog hendelse", aktorId.get())
        db.update("DELETE FROM ${TABLE_NAME} WHERE ${AKTOR_ID} = ?", aktorId.get())
    }
}