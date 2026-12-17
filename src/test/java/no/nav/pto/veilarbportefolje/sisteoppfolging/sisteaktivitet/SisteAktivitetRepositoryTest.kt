package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.config.ApplicationConfigTest
import no.nav.pto.veilarbportefolje.database.PostgresTable.SISTE_OPPFOLGING_HENDELSE_AKTIVITET.*
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate

@SpringBootTest(classes = [ApplicationConfigTest::class])
class SisteAktivitetRepositoryTest(
    @param:Autowired private val repository: SisteAktivitetRepository,
    @param:Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @BeforeEach
    fun reset() {
        jdbcTemplate.update("TRUNCATE TABLE ${TABLE_NAME}")
    }

    @Test
    fun `erstatter tidligere hendelser og lagrer bare hendelser med verdi`() {
        val aktorId = "aktor-123"
        repository.oppdaterSisteAktivitet(
            AktorId.of(aktorId),
            melding(
                samtale = AktivitetReferenseDTO("2026-01-01T10:00:00Z", "aktivitet-samtale"),
                gjennomforteMote = AktivitetReferenseDTO("2026-01-02T10:00:00Z", "aktivitet-gjennomforte"),
                nesteMote = AktivitetReferenseDTO("2026-01-03T10:00:00Z", "aktivitet-planlagt"),
            ),
            KafkaRecordMetadata(partition = 1, offset = 10L, key = aktorId),
        )

        repository.oppdaterSisteAktivitet(
            AktorId.of(aktorId),
            melding(
                samtale = null,
                gjennomforteMote = AktivitetReferenseDTO("2026-02-01T10:00:00Z", "aktivitet-ny"),
                nesteMote = null,
            ),
            KafkaRecordMetadata(partition = 3, offset = 21L, key = aktorId),
        )

        val rows = jdbcTemplate.queryForList(
            """
                SELECT ${AKTIVITET_ID},${AKTOR_ID},${TIDSPUNKT},${HENDELSES_TYPE},${KAFKA_KEY},${KAFKA_OFFSET},${KAFKA_PARTITION}
                FROM ${TABLE_NAME}
                WHERE ${AKTOR_ID} = ?
            """.trimIndent(),
            aktorId,
        )

        assertThat(rows).hasSize(1)
        assertThat(rows.single())
            .containsEntry("aktivitet_id", "aktivitet-ny")
            .containsEntry("aktor_id", aktorId)
            .containsEntry("tidspunkt", "2026-02-01T10:00:00Z")
            .containsEntry("hendelses_type", "sisteGjennomforteMote")
            .containsEntry("kafka_key", aktorId)
            .containsEntry("kafka_offset", 21L)
            .containsEntry("kafka_partition", 3)
    }

    @Test
    fun `lagrer ikke hendelser nar alle feltene er null`() {
        val aktorId = "aktor-456"

        repository.oppdaterSisteAktivitet(
            AktorId.of(aktorId),
            melding(
                samtale = AktivitetReferenseDTO("2026-01-01T10:00:00Z", "aktivitet-gammel"),
                gjennomforteMote = null,
                nesteMote = null,
            ),
            KafkaRecordMetadata(partition = 0, offset = 1L, key = aktorId),
        )

        repository.oppdaterSisteAktivitet(
            AktorId.of(aktorId),
            melding(samtale = null, gjennomforteMote = null, nesteMote = null),
            KafkaRecordMetadata(partition = 0, offset = 2L, key = aktorId),
        )

        assertThat(antallRader(aktorId)).isZero()
    }

    @Test
    fun `sletter hendelser ved tombstone`() {
        val aktorId = "aktor-789"
        repository.oppdaterSisteAktivitet(
            AktorId.of(aktorId),
            melding(
                samtale = AktivitetReferenseDTO("2026-01-01T10:00:00Z", "aktivitet"),
                gjennomforteMote = null,
                nesteMote = null,
            ),
            KafkaRecordMetadata(partition = 0, offset = 1L, key = aktorId),
        )

        repository.slettSisteAktivitet(AktorId.of(aktorId))

        assertThat(antallRader(aktorId)).isZero()
    }

    private fun antallRader(aktorId: String): Int =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM ${TABLE_NAME} WHERE ${AKTOR_ID} = ?",
            Int::class.java,
            aktorId,
        )!!

    private fun melding(
        samtale: AktivitetReferenseDTO?,
        gjennomforteMote: AktivitetReferenseDTO?,
        nesteMote: AktivitetReferenseDTO?,
    ) = SisteAktivitetMeldingDTO(
        sisteSamtalereferat = samtale,
        sisteGjennomforteMote = gjennomforteMote,
        nestePlanlagteMote = nesteMote,
    )
}
