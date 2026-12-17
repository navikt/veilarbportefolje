package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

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

class SisteDialogServiceTest {
    private val repository = mock(SisteDialogRepository::class.java)
    private val oppfolgingRepository = mock(OppfolgingRepositoryV2::class.java)
    private val opensearchIndexer = mock(OpensearchIndexer::class.java)
    private val service = SisteDialogService(
        repository,
        oppfolgingRepository,
        opensearchIndexer,
    )

    @Test
    fun `lagrer melding nar bruker er under oppfolging med aktiv ident`() {
        val aktorId = "aktor-id"
        val melding = SisteDialogMeldingDTO(
            sisteMeldingVeileder = DialogReferenseDTO("2026-01-01T10:00:00Z", 101L),
            sisteMeldingBruker = DialogReferenseDTO("2026-01-02T10:00:00Z", 102L),
        )
        val metadata = KafkaRecordMetadata(partition = 2, offset = 42L, key = aktorId)
        `when`(oppfolgingRepository.erUnderOppfolgingOgErAktivIdent(AktorId.of(aktorId))).thenReturn(true)

        service.behandleKafkaRecord(
            ConsumerRecord("siste-dialog-hendelse-v1", 2, 42L, aktorId, melding),
        )

        verify(repository).oppdaterSisteDialog(AktorId.of(aktorId), melding, metadata)
        verify(opensearchIndexer).indekser(AktorId.of(aktorId))
    }

    @Test
    fun `sletter dialog nar bruker ikke er under oppfolging`() {
        val aktorId = "aktor-id"
        val melding = SisteDialogMeldingDTO(
            sisteMeldingVeileder = DialogReferenseDTO("2026-01-01T10:00:00Z", 101L),
            sisteMeldingBruker = null,
        )
        `when`(oppfolgingRepository.erUnderOppfolgingOgErAktivIdent(AktorId.of(aktorId))).thenReturn(false)

        service.behandleKafkaRecord(
            ConsumerRecord("siste-dialog-hendelse-v1", 2, 42L, aktorId, melding),
        )

        verify(repository).slettSisteDialog(AktorId.of(aktorId))
        verify(opensearchIndexer).indekser(AktorId.of(aktorId))
        verifyNoMoreInteractions(repository)
        verify(oppfolgingRepository).erUnderOppfolgingOgErAktivIdent(AktorId.of(aktorId))
    }

    @Test
    fun `sletter dialog ved tombstone uten oppfolgingssjekk`() {
        val aktorId = "aktor-id"
        val record = ConsumerRecord<String, SisteDialogMeldingDTO?>(
            "siste-dialog-hendelse-v1",
            2,
            43L,
            aktorId,
            null,
        )

        service.behandleKafkaRecord(record)

        verify(repository).slettSisteDialog(AktorId.of(aktorId))
        verify(opensearchIndexer).indekser(AktorId.of(aktorId))
        verifyNoInteractions(oppfolgingRepository)
    }
}
