package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.config.ApplicationConfigTest
import no.nav.pto.veilarbportefolje.database.PostgresTable.SISTE_OPPFOLGING_HENDELSE_DIALOG.*
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate

@SpringBootTest(classes = [ApplicationConfigTest::class])
class SisteDialogRepositoryTest(
    @param:Autowired private val repository: SisteDialogRepository,
    @param:Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @BeforeEach
    fun reset() {
        jdbcTemplate.update("TRUNCATE TABLE ${TABLE_NAME}")
    }

    @Test
    fun `erstatter tidligere dialoger og lagrer bare dialoger med verdi`() {
        val aktorId = "aktor-dialog-123"
        repository.oppdaterSisteDialog(
            AktorId.of(aktorId),
            melding(
                veileder = DialogReferenseDTO("2026-01-01T10:00:00Z", 101L),
                bruker = DialogReferenseDTO("2026-01-02T10:00:00Z", 102L),
            ),
            KafkaRecordMetadata(partition = 1, offset = 10L, key = aktorId),
        )

        repository.oppdaterSisteDialog(
            AktorId.of(aktorId),
            melding(
                veileder = null,
                bruker = DialogReferenseDTO("2026-02-01T10:00:00Z", 202L),
            ),
            KafkaRecordMetadata(partition = 3, offset = 21L, key = aktorId),
        )

        val rows = jdbcTemplate.queryForList(
            """
                SELECT ${AKTOR_ID},${VEILEDER_DIALOG_ID},${VEILEDER_DIALOG_TIDSPUNKT},${BRUKER_DIALOG_ID},${BRUKER_DIALOG_TIDSPUNKT},
                ${KAFKA_KEY},${KAFKA_OFFSET},${KAFKA_PARTITION}
                FROM ${TABLE_NAME}
                WHERE ${AKTOR_ID} = ?
            """.trimIndent(),
            aktorId,
        )

        assertThat(rows).hasSize(1)
        assertThat(rows.single())
            .containsEntry(AKTOR_ID.lowercase(), aktorId)
            .containsEntry(VEILEDER_DIALOG_ID.lowercase(), null)
            .containsEntry(VEILEDER_DIALOG_TIDSPUNKT.lowercase(), null)
            .containsEntry(BRUKER_DIALOG_ID.lowercase(), "202")
            .containsEntry(BRUKER_DIALOG_TIDSPUNKT.lowercase(), "2026-02-01T10:00:00Z")
            .containsEntry(KAFKA_KEY.lowercase(), aktorId)
            .containsEntry(KAFKA_OFFSET.lowercase(), 21L)
            .containsEntry(KAFKA_PARTITION.lowercase(), 3)
    }

    @Test
    fun `sletter dialoger ved melding med bare null felter`() {
        val aktorId = "aktor-dialog-456"
        repository.oppdaterSisteDialog(
            AktorId.of(aktorId),
            melding(
                veileder = DialogReferenseDTO("2026-01-01T10:00:00Z", 301L),
                bruker = null,
            ),
            KafkaRecordMetadata(partition = 0, offset = 1L, key = aktorId),
        )

        repository.oppdaterSisteDialog(
            AktorId.of(aktorId),
            melding(veileder = null, bruker = null),
            KafkaRecordMetadata(partition = 0, offset = 2L, key = aktorId),
        )

        assertThat(antallRader(aktorId)).isZero()
    }

    @Test
    fun `sletter dialoger for aktor`() {
        val aktorId = "aktor-dialog-789"
        repository.oppdaterSisteDialog(
            AktorId.of(aktorId),
            melding(
                veileder = DialogReferenseDTO("2026-01-01T10:00:00Z", 401L),
                bruker = null,
            ),
            KafkaRecordMetadata(partition = 0, offset = 1L, key = aktorId),
        )

        repository.slettSisteDialog(AktorId.of(aktorId))

        assertThat(antallRader(aktorId)).isZero()
    }

    private fun antallRader(aktorId: String): Int =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM ${TABLE_NAME} WHERE $AKTOR_ID = ?",
            Int::class.java,
            aktorId,
        )!!

    private fun melding(
        veileder: DialogReferenseDTO?,
        bruker: DialogReferenseDTO?,
    ) = SisteDialogMeldingDTO(
        sisteMeldingVeileder = veileder,
        sisteMeldingBruker = bruker,
    )
}
