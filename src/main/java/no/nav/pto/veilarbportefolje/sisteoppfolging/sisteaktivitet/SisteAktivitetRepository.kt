package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.database.PostgresTable.SISTE_OPPFOLGING_HENDELSE_AKTIVITET
import no.nav.pto.veilarbportefolje.database.PostgresTable.SISTE_OPPFOLGING_HENDELSE_AKTIVITET.*
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.util.SecureLog.secureLog
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
class SisteAktivitetRepository(private val db: JdbcTemplate) {

    @Transactional
    fun  oppdaterSisteAktivitet(
        aktorId: AktorId,
        sisteOppfolgingsAktivitetMelding: SisteAktivitetMeldingDTO,
        metadata: KafkaRecordMetadata,
    ) {

        //Tabellen skal kun inneholde brukerens siste aktiviteter.
        //Eksisterende aktiviteter derfor slettes før nye lagres, for å unngå utdaterte data.
        slettSisteAktivitet(aktorId)

        val hendelser = listOf(
            "sisteSamtalereferat" to sisteOppfolgingsAktivitetMelding.sisteSamtalereferat,
            "sisteGjennomforteMote" to sisteOppfolgingsAktivitetMelding.sisteGjennomforteMote,
            "nestePlanlagteMote" to sisteOppfolgingsAktivitetMelding.nestePlanlagteMote,
        )

        secureLog.info("Lagrer nye siste aktivitet hendelser for aktor_id: {}", aktorId.get())

        hendelser.forEach { (hendelsesType, aktivitet) ->
            if (aktivitet != null) {
                db.update(
                    """
                        INSERT INTO $TABLE_NAME (
                            $AKTIVITET_ID,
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
                    aktivitet.id,
                    aktorId.get(),
                    aktivitet.tidspunkt,
                    hendelsesType,
                    aktorId.get(),
                    metadata.offset,
                    metadata.partition,
                )
            }
        }
    }

    fun slettSisteAktivitet(aktorId: AktorId) {
        secureLog.info("Sletter siste aktivitet for aktor_id: {}, siden bruker har fått ny siste aktivitet hendelse", aktorId.get())
        db.update("DELETE FROM $TABLE_NAME WHERE $AKTOR_ID = ?", aktorId.get())
    }
}