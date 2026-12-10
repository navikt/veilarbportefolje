package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
class SisteAktivitetRepository(private val db: JdbcTemplate) {

    @Transactional
    fun oppdaterSisteAktivitet(
        sisteOppfolgingsAktivitetMelding: SisteOppfolgingsAktivitetMelding?,
        metadata: KafkaRecordMetadata,
    ) {
        val kafkaKey = requireNotNull(metadata.key) {
            "Kafka-siste-aktivitet-melding mangler key."
        }

        db.update(
            "DELETE FROM siste_oppfolging_hendelse_aktivitet WHERE aktor_id = ?",
            kafkaKey,
        )

        if (sisteOppfolgingsAktivitetMelding == null) {
            return
        }

        val hendelser = listOf(
            "sisteSamtalereferat" to sisteOppfolgingsAktivitetMelding.sisteSamtalereferat,
            "sisteGjennomforteMote" to sisteOppfolgingsAktivitetMelding.sisteGjennomforteMote,
            "nestePlanlagteMote" to sisteOppfolgingsAktivitetMelding.nestePlanlagteMote,
        )

        hendelser.forEach { (hendelsesType, aktivitet) ->
            if (aktivitet != null) {
                db.update(
                    """
                        INSERT INTO siste_oppfolging_hendelse_aktivitet (
                            aktivitet_id,
                            aktor_id,
                            tidspunkt,
                            hendelses_type,
                            kafka_key,
                            kafka_offset,
                            kafka_partition,
                            rad_opprettet,
                            rad_sist_endret
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """.trimIndent(),
                    aktivitet.id,
                    kafkaKey,
                    aktivitet.tidspunkt,
                    hendelsesType,
                    kafkaKey,
                    metadata.offset,
                    metadata.partition,
                )
            }
        }
    }
}