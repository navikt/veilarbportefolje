package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordConsumerService
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import org.springframework.stereotype.Service

@Service
class SisteDialogService (
    private val sisteDialogRepository: SisteDialogRepository,
    private val oppfolgingRepository: OppfolgingRepositoryV2,
) : KafkaRecordConsumerService<SisteDialogMeldingDTO?>() {

    override fun behandleKafkaMeldingMedMetadata(
        kafkaRecord: SisteDialogMeldingDTO?,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        val kafkaKey = AktorId.of(requireNotNull(kafkaRecordMetadata.key) {
            "Kafka-siste-dialog-melding mangler key."
        })

        /*kafkaRecordValue kan være null når produsenten sender tombstone i Kafka-verdien,
          som en indikator for at bruker ikke lenger er under oppfølging*/
        if (kafkaRecord == null || !oppfolgingRepository.erUnderOppfolgingOgErAktivIdent(kafkaKey)) {
            sisteDialogRepository.slettSisteDialog(kafkaKey)
            return
        }

        sisteDialogRepository.oppdaterSisteDialog(kafkaKey, kafkaRecord, kafkaRecordMetadata)
    }
}