package no.nav.pto.veilarbportefolje.oppfolging

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.config.ApplicationConfigTest
import no.nav.pto.veilarbportefolje.database.PostgresTable.KAFKA_OPPFOLGINGSPERIODE_MELDING
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.oppfolging.dto.AvsluttetOppfolgingsperiodeDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.KontorDto
import no.nav.pto.veilarbportefolje.oppfolging.dto.OppfolgingsKontorEndretDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.SisteEndringsType
import no.nav.pto.veilarbportefolje.oppfolging.dto.StartOppfolgingsperiodeDTO
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.ZonedDateTime
import java.util.UUID

@SpringBootTest(classes = [ApplicationConfigTest::class])
class OppfolgingsRepositoryTest(
    @param:Autowired private val repository: OppfolgingsRepository,
    @param:Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @BeforeEach
    fun reset() {
        jdbcTemplate.update("TRUNCATE TABLE ${KAFKA_OPPFOLGINGSPERIODE_MELDING.TABLE_NAME}")
    }

    @Test
    fun `lagrer og henter oppfolgingsperiode med tilhorende data`() {
        val melding = startOppfolgingsperiode()
        val metadata = KafkaRecordMetadata(partition = 3, offset = 42L, key = "record-key")

        repository.oppdaterOppfolgingsperiode(melding, metadata)

        val resultat = repository.hentOppfolgingData(AktorId.of(melding.aktorId))

        assertThat(resultat).hasValueSatisfying {
            assertThat(it.aktorId).isEqualTo(AktorId.of(melding.aktorId))
            assertThat(it.fnr.get()).isEqualTo(melding.ident)
            assertThat(it.navKontorId).isEqualTo(melding.kontor?.kontorId)
            assertThat(it.navKontorNavn).isEqualTo(melding.kontor?.kontorNavn)
            assertThat(it.startDato).isEqualTo(Timestamp.from(melding.startTidspunkt.toInstant()))
            assertThat(it.sluttDato).isNull()
            assertThat(it.oppfolgingsperiodeId).isEqualTo(melding.oppfolgingsperiodeUuid)
            assertThat(it.sisteEndringsType).isEqualTo(melding.sisteEndringsType)
            assertThat(it.producerTimestamp).isEqualTo(Timestamp.from(melding.producerTimestamp.toInstant()))
        }
    }

    @Test
    fun `returnerer tom optional nar oppfolgingsperiode ikke finnes`() {
        assertThat(repository.hentOppfolgingData(AktorId.of("ikke-funnet"))).isEmpty
    }

    @Test
    fun `sletter oppfolgingsperiode`() {
        val aktorId = "1234567890123"
        val startPeriodeMelding = startOppfolgingsperiode(aktorId = aktorId)
        val avsluttetPeriodeMelding = avsluttetOppfolgingsperiode(aktorId = aktorId)

        //sett bruker under oppfolging
        repository.oppdaterOppfolgingsperiode(startPeriodeMelding, KafkaRecordMetadata(partition = 0, offset = 1L, key = "record-key"))

        //slett bruker under oppfolging
        repository.slettSisteOppfolgingsPeriode(AktorId.of( avsluttetPeriodeMelding.aktorId))

        assertThat(repository.hentOppfolgingData(AktorId.of(avsluttetPeriodeMelding.aktorId))).isEmpty
    }

    @Test
    fun `oppdaterer eksisterende oppfolgingsperiode med ny Nav-kontor`() {
        val aktorId = "1234567890123"
        val forsteMelding = startOppfolgingsperiode(aktorId = aktorId)
        val oppdatertMelding = endreArbeidsoppfolgingskontor(
            aktorId = aktorId,
            ident = "10987654321",
            kontorId = "5678",
            kontorNavn = "Ny Kontor Navn"
        )

        repository.oppdaterOppfolgingsperiode(forsteMelding, KafkaRecordMetadata(partition = 0, offset = 1L, key = "forste"))
        repository.oppdaterOppfolgingsKontor(oppdatertMelding, KafkaRecordMetadata(partition = 1, offset = 2L, key = "andre"))

        val resultat = repository.hentOppfolgingData(AktorId.of(aktorId))
        assertThat(resultat).hasValueSatisfying {
            assertThat(it.fnr.get()).isEqualTo(oppdatertMelding.ident)
            assertThat(it.navKontorId).isEqualTo(oppdatertMelding.kontor.kontorId)
            assertThat(it.oppfolgingsperiodeId).isEqualTo(oppdatertMelding.oppfolgingsperiodeUuid)
        }
    }

    private fun startOppfolgingsperiode(
        aktorId: String = "1234567890123",
        ident: String = "12345678901",
    ) = StartOppfolgingsperiodeDTO(
        oppfolgingsperiodeUuid = UUID.randomUUID(),
        sisteEndringsType = SisteEndringsType.OPPFOLGING_STARTET,
        aktorId = aktorId,
        ident = ident,
        startTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z"),
        kontor = null,
        producerTimestamp = ZonedDateTime.parse("2026-01-01T10:01:00Z"),
    )

    private fun endreArbeidsoppfolgingskontor(
        aktorId: String = "1234567890123",
        ident: String = "12345678901",
        kontorId: String = "1234",
        kontorNavn: String = "KontorNavn",
    ) = OppfolgingsKontorEndretDTO(
        oppfolgingsperiodeUuid = UUID.randomUUID(),
        sisteEndringsType = SisteEndringsType.ARBEIDSOPPFOLGINGSKONTOR_ENDRET,
        aktorId = aktorId,
        ident = ident,
        startTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z"),
        kontor = KontorDto(kontorNavn = kontorNavn, kontorId = kontorId),
        producerTimestamp = ZonedDateTime.parse("2026-01-01T10:01:00Z"),
    )

    private fun avsluttetOppfolgingsperiode(
        aktorId: String = "1234567890123",
        ident: String = "12345678901",
        kontorId: String = "1234",
    ) = AvsluttetOppfolgingsperiodeDTO(
        oppfolgingsperiodeUuid = UUID.randomUUID(),
        sisteEndringsType = SisteEndringsType.OPPFOLGING_AVSLUTTET,
        aktorId = aktorId,
        ident = ident,
        startTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z"),
        kontor = KontorDto(kontorNavn = "Nav", kontorId = kontorId),
        sluttTidspunkt = ZonedDateTime.parse("2026-01-02T10:00:00Z"),
        producerTimestamp = ZonedDateTime.parse("2026-01-01T10:01:00Z"),
    )
}
