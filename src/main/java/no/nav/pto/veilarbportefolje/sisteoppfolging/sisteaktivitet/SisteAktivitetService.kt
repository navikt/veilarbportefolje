package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

import no.nav.pto.veilarbportefolje.kafka.KafkaRecordConsumerService
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import org.springframework.stereotype.Service

@Service
class SisteAktivitetService (
    val sisteAktivitetRepository: SisteAktivitetRepository
) : KafkaRecordConsumerService<SisteOppfolgingsAktivitetMelding?>() {

    override fun behandleKafkaMeldingMedMetadata(
        kafkaRecord: SisteOppfolgingsAktivitetMelding?,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        sisteAktivitetRepository.oppdaterSisteAktivitet(kafkaRecord, kafkaRecordMetadata)
    }
}