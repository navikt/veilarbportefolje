package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify

class SisteAktivitetServiceTest {
    private val repository = mock(SisteAktivitetRepository::class.java)
    private val service = SisteAktivitetService(repository)

    @Test
    fun `videresender tombstone med kafka metadata`() {
        val record = ConsumerRecord<String, SisteOppfolgingsAktivitetMelding?>(
            "siste-aktivitet-hendelse-v1",
            2,
            42L,
            "aktor-id",
            null,
        )

        service.behandleKafkaRecord(record)

        verify(repository).oppdaterSisteAktivitet(
            null,
            KafkaRecordMetadata(partition = 2, offset = 42L, key = "aktor-id"),
        )
    }
}
