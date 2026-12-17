package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexer
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`

class SisteAktivitetServiceTest {
    private val repository = mock(SisteAktivitetRepository::class.java)
    private val oppfolgingRepository = mock(OppfolgingRepositoryV2::class.java)
    private val opensearchIndexer = mock(OpensearchIndexer::class.java)
    private val service = SisteAktivitetService(repository, oppfolgingRepository, opensearchIndexer)

    @Test
    fun `lagrer melding nar bruker er under oppfolging med aktiv ident`() {
        val aktorId = "aktor-id"
        val melding = SisteAktivitetMeldingDTO(
            sisteSamtalereferat = null,
            sisteGjennomforteMote = null,
            nestePlanlagteMote = null,
        )
        val metadata = KafkaRecordMetadata(partition = 2, offset = 41L, key = aktorId)
        `when`(oppfolgingRepository.erUnderOppfolgingOgErAktivIdent(AktorId.of(aktorId))).thenReturn(true)

        service.behandleKafkaRecord(
            ConsumerRecord("siste-aktivitet-hendelse-v1", 2, 41L, aktorId, melding),
        )

        verify(repository).oppdaterSisteAktivitet(AktorId.of(aktorId), melding, metadata)
        verify(opensearchIndexer).indekser(AktorId.of(aktorId))
    }

    @Test
    fun `sletter tidligere data og ignorerer vanlig melding nar bruker ikke er under oppfolging`() {
        val aktorId = "aktor-id"
        val melding = SisteAktivitetMeldingDTO(
            sisteSamtalereferat = null,
            sisteGjennomforteMote = null,
            nestePlanlagteMote = null,
        )
        `when`(oppfolgingRepository.erUnderOppfolgingOgErAktivIdent(AktorId.of(aktorId))).thenReturn(false)

        service.behandleKafkaRecord(
            ConsumerRecord("siste-aktivitet-hendelse-v1", 2, 41L, aktorId, melding),
        )

        verify(repository).slettSisteAktivitet(AktorId.of(aktorId))
        verify(opensearchIndexer).indekser(AktorId.of(aktorId))
        verifyNoMoreInteractions(repository)
        verify(oppfolgingRepository).erUnderOppfolgingOgErAktivIdent(AktorId.of(aktorId))
    }

    @Test
    fun `sletter tombstone uten oppfolgingssjekk`() {
        val aktorId = "aktor-id"
        val record = ConsumerRecord<String, SisteAktivitetMeldingDTO?>(
            "siste-aktivitet-hendelse-v1",
            2,
            42L,
            aktorId,
            null,
        )

        service.behandleKafkaRecord(record)

        verify(repository).slettSisteAktivitet(AktorId.of(aktorId))
        verify(opensearchIndexer).indekser(AktorId.of(aktorId))
        verifyNoInteractions(oppfolgingRepository)
    }
}
