package no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingAvsluttetService
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingStartetService
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.time.ZonedDateTime
import java.util.UUID

class SisteOppfolgingsPeriodeServiceTest {
    private val sisteOppfolgingsPeriodeRepository = mock(SisteOppfolgingsPeriodeRepository::class.java)
    private val oppfolgingAvsluttetService = mock(OppfolgingAvsluttetService::class.java)
    private val service = SisteOppfolgingsPeriodeService(sisteOppfolgingsPeriodeRepository, oppfolgingAvsluttetService)

    @Test
    fun `videresender ny oppfolgingsperiode med metadata`() {
        val melding = StartOppfolgingsperiodeDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID().toString(),
            sisteEndringsType = SisteEndringsType.OPPFOLGING_STARTET,
            aktorId = "123456",
            ident = "12345678901",
            startTidspunkt = "2026-01-01T10:00:00Z",
            kontor = KontorDto(kontorNavn = "Nav", kontorId = "1234"),
        )
        val metadata = KafkaRecordMetadata(partition = 2, offset = 42L, key = "melding")

        service.behandleKafkaMeldingMedMetadata(melding, metadata)

        verify(sisteOppfolgingsPeriodeRepository).oppdaterOppfolgingsperiode(melding, metadata)
        verifyNoInteractions(oppfolgingAvsluttetService)
    }

    @Test
    fun `videresender endret oppfolgingskontor med metadata`() {
        val melding = EndreOppfolgingsKontorDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID().toString(),
            sisteEndringsType = SisteEndringsType.ARBEIDSOPPFOLGINGSKONTOR_ENDRET,
            aktorId = "123456",
            ident = "12345678901",
            startTidspunkt = "2026-01-01T10:00:00Z",
            kontor = KontorDto(kontorNavn = "Nav", kontorId = "1234"),
        )
        val metadata = KafkaRecordMetadata(partition = 2, offset = 42L, key = "melding")

        service.behandleKafkaMeldingMedMetadata(melding, metadata)

        verify(sisteOppfolgingsPeriodeRepository).oppdaterOppfolgingsKontor(melding, metadata)
        verifyNoInteractions(oppfolgingAvsluttetService)
    }

    @Test
    fun `avslutter oppfolgingsperiode nar datoene er gyldige`() {
        val aktorId = "123456"
        val startTidspunkt = ZonedDateTime.parse("2026-01-01T10:00:00Z")
        val avsluttetTidspunkt = ZonedDateTime.parse("2026-01-02T10:00:00Z")
        val melding = AvsluttetOppfolgingsperiodeDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID().toString(),
            sisteEndringsType = SisteEndringsType.OPPFOLGING_AVSLUTTET,
            aktorId = aktorId,
            ident = "12345678901",
            startTidspunkt = startTidspunkt.toString(),
            sluttTidspunkt = avsluttetTidspunkt.toString(),
        )

        service.behandleKafkaMeldingMedMetadata(melding, KafkaRecordMetadata(0, 1L, aktorId))

        verify(oppfolgingAvsluttetService).behandleAvsluttOppfolgingsperiode(
            AktorId.of(aktorId),
            avsluttetTidspunkt,
        )
        verifyNoInteractions(sisteOppfolgingsPeriodeRepository)
    }

    @Test
    fun `ignorerer melding uten aktorId`() {
        val melding = StartOppfolgingsperiodeDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID().toString(),
            sisteEndringsType = SisteEndringsType.OPPFOLGING_STARTET,
            aktorId = "",
            ident = "12345678901",
            startTidspunkt = "2026-01-01T10:00:00Z",
            kontor = KontorDto(kontorNavn = "Nav", kontorId = "1234"),
        )

        service.behandleKafkaMeldingMedMetadata(melding, KafkaRecordMetadata(0, 1L, null))

        verifyNoInteractions(sisteOppfolgingsPeriodeRepository, oppfolgingAvsluttetService)
    }

    @Test
    fun `ignorerer avslutning nar starttidspunkt er etter slutttidspunkt`() {
        val aktorId = "123456"
        val melding = AvsluttetOppfolgingsperiodeDTO(
            oppfolgingsperiodeUuid = UUID.randomUUID().toString(),
            sisteEndringsType = SisteEndringsType.OPPFOLGING_AVSLUTTET,
            aktorId = aktorId,
            ident = "12345678901",
            startTidspunkt = "2026-01-02T10:00:00Z",
            sluttTidspunkt = "2026-01-01T10:00:00Z",
        )

        service.behandleKafkaMeldingMedMetadata(melding, KafkaRecordMetadata(0, 1L, aktorId))

        verifyNoInteractions(sisteOppfolgingsPeriodeRepository, oppfolgingAvsluttetService)
    }
}