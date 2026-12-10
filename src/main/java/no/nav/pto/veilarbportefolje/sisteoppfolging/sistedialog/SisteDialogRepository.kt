package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

import no.nav.pto.veilarbportefolje.database.PostgresTable.SISTE_OPPFOLGING_HENDELSE_DIALOG.*
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
class SisteDialogRepository(private val db: JdbcTemplate) {

    @Transactional
    fun oppdaterSisteDialog(
        sisteDialogMelding: SisteDialogMelding?,
        metadata: KafkaRecordMetadata,
    ) {
        val kafkaKey = requireNotNull(metadata.key) {
            "Kafka-siste-dialog-melding mangler key."
        }

        db.update(
            "DELETE FROM $TABLE_NAME WHERE $AKTOR_ID = ?",
            kafkaKey,
        )

        if (sisteDialogMelding == null) {
            return
        }

        val hendelser = listOf(
            "sisteMeldingVeileder" to sisteDialogMelding.sisteMeldingVeileder,
            "sisteMeldingBruker" to sisteDialogMelding.sisteMeldingBruker,
        )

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
                    dialog.id,
                    kafkaKey,
                    dialog.tidspunkt,
                    hendelsesType,
                    kafkaKey,
                    metadata.offset,
                    metadata.partition,
                )
            }
        }
    }
}