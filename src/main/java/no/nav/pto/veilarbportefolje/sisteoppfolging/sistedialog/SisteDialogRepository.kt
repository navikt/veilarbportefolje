package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.database.PostgresTable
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

        val hendelser = listOf(
            "sisteMeldingVeileder" to sisteDialogMeldingDTO.sisteMeldingVeileder,
            "sisteMeldingBruker" to sisteDialogMeldingDTO.sisteMeldingBruker,
        )

        secureLog.info("Lagrer nye siste dialog hendelser for aktor_id: {}", aktorId.get())

        hendelser.forEach { (hendelsesType, dialog) ->
            if (dialog != null) {
                db.update(
                    """
                        INSERT INTO $TABLE_NAME (
                            $DIALOG_ID,
                            $AKTOR_ID,
                            $TIDSPUNKT,
                            $HENDELSES_TYPE,
                            $KAFKA_KEY,
                            $KAFKA_OFFSET,
                            $KAFKA_PARTITION,
                            $RAD_OPPRETTET,
                            $RAD_SIST_ENDRET
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """.trimIndent(),
                    dialog.dialogId.toString(),
                    aktorId.get(),
                    dialog.tidspunkt,
                    hendelsesType,
                    aktorId.get(),
                    metadata.offset,
                    metadata.partition,
                )
            }
        }
    }

    fun slettSisteDialog(aktorId: AktorId) {
        secureLog.info("Sletter siste dialog for aktor_id: {}, siden bruker har fått ny dialog hendelse", aktorId.get())
        db.update("DELETE FROM ${TABLE_NAME} WHERE ${AKTOR_ID} = ?", aktorId.get())
    }
}