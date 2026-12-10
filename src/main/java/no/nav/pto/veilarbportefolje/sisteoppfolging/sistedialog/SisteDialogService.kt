package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

import no.nav.pto.veilarbportefolje.kafka.KafkaRecordConsumerService
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.SisteDialogRepository
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.SisteDialogMelding
import org.springframework.stereotype.Service

@Service
class SisteDialogService (
    val sisteDialogRepository: SisteDialogRepository
) : KafkaRecordConsumerService<SisteDialogMelding?>() {

    override fun behandleKafkaMeldingMedMetadata(
        kafkaRecord: SisteDialogMelding?,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        sisteDialogRepository.oppdaterSisteDialog(kafkaRecord, kafkaRecordMetadata)
    }
}