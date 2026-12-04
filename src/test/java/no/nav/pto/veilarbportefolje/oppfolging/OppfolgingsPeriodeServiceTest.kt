package no.nav.pto.veilarbportefolje.oppfolging

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.oppfolging.dto.AvsluttetOppfolgingsperiodeDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.KontorDto
import no.nav.pto.veilarbportefolje.oppfolging.dto.OppfolgingsKontorEndretDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.SisteEndringsType
import no.nav.pto.veilarbportefolje.oppfolging.dto.StartOppfolgingsperiodeDTO
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.time.ZonedDateTime
import java.util.UUID

class OppfolgingsPeriodeServiceTest {
    private val oppfolgingStartetService = mock(OppfolgingStartetService::class.java)
    private val oppfolgingAvsluttetService = mock(OppfolgingAvsluttetService::class.java)
    private val service = OppfolgingsPeriodeService(oppfolgingStartetService, oppfolgingAvsluttetService)

    @Test
    fun `videresender ny oppfolgingsperiode med metadata`() {
        val melding = StartOppfolgingsperiodeDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID(),
            sisteEndringsType = SisteEndringsType.OPPFOLGING_STARTET,
            aktorId = "123456",
            ident = "12345678901",
            startTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z"),
            kontor = KontorDto(kontorNavn = "Nav", kontorId = "1234"),
        )
        val metadata = KafkaRecordMetadata(partition = 2, offset = 42L, key = "melding")

        service.behandleKafkaMeldingMedMetadata(melding, metadata)

        verify(oppfolgingStartetService).behandleOppfolgingStartetMelding(melding, metadata)
        verifyNoInteractions(oppfolgingAvsluttetService)
    }

    @Test
    fun `videresender endret oppfolgingskontor med metadata`() {
        val melding = OppfolgingsKontorEndretDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID(),
            sisteEndringsType = SisteEndringsType.ARBEIDSOPPFOLGINGSKONTOR_ENDRET,
            aktorId = "123456",
            ident = "12345678901",
            startTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z"),
            kontor = KontorDto(kontorNavn = "Nav", kontorId = "1234"),
        )
        val metadata = KafkaRecordMetadata(partition = 2, offset = 42L, key = "melding")

        service.behandleKafkaMeldingMedMetadata(melding, metadata)

        verify(oppfolgingStartetService).behandleOppfolgingsKontorEndretMelding(melding, metadata)
        verifyNoInteractions(oppfolgingAvsluttetService)
    }

    @Test
    fun `avslutter oppfolgingsperiode nar datoene er gyldige`() {
        val aktorId = "123456"
        val startTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z")
        val avsluttetTidspunkt = ZonedDateTime.parse("2026-01-02T10:00:00Z")
        val melding = AvsluttetOppfolgingsperiodeDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID(),
            sisteEndringsType = SisteEndringsType.OPPFOLGING_AVSLUTTET,
            aktorId = aktorId,
            ident = "12345678901",
            startTidspunkt = startTidspunkt,
            sluttTidspunkt = avsluttetTidspunkt,
        )

        service.behandleKafkaMeldingMedMetadata(melding, KafkaRecordMetadata(0, 1L, aktorId))

        verify(oppfolgingAvsluttetService).behandleAvsluttOppfolgingsperiode(
            AktorId.of(aktorId),
            avsluttetTidspunkt,
        )
        verifyNoInteractions(oppfolgingStartetService)
    }

    @Test
    fun `ignorerer melding uten aktorId`() {
        val melding = StartOppfolgingsperiodeDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID(),
            sisteEndringsType = SisteEndringsType.OPPFOLGING_STARTET,
            aktorId = "",
            ident = "12345678901",
            startTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z"),
            kontor = KontorDto(kontorNavn = "Nav", kontorId = "1234"),
        )

        service.behandleKafkaMeldingMedMetadata(melding, KafkaRecordMetadata(0, 1L, null))

        verifyNoInteractions(oppfolgingStartetService, oppfolgingAvsluttetService)
    }

    @Test
    fun `ignorerer avslutning nar starttidspunkt er etter slutttidspunkt`() {
        val aktorId = "123456"
        val melding = AvsluttetOppfolgingsperiodeDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID(),
            sisteEndringsType = SisteEndringsType.OPPFOLGING_AVSLUTTET,
            aktorId = aktorId,
            ident = "12345678901",
            startTidspunkt = ZonedDateTime.parse("2026-01-02T10:00:00Z"),
            sluttTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z"),
        )

        service.behandleKafkaMeldingMedMetadata(melding, KafkaRecordMetadata(0, 1L, aktorId))

        verifyNoInteractions(oppfolgingStartetService, oppfolgingAvsluttetService)
    }
}
