package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordConsumerService
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import org.springframework.stereotype.Service

@Service
class SisteAktivitetService (
    private val sisteAktivitetRepository: SisteAktivitetRepository,
    private val oppfolgingRepository: OppfolgingRepositoryV2,
) : KafkaRecordConsumerService<SisteOppfolgingsAktivitetMelding?>() {

    override fun behandleKafkaMeldingMedMetadata(
        kafkaRecord: SisteOppfolgingsAktivitetMelding?,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        val kafkaKey = AktorId.of(requireNotNull(kafkaRecordMetadata.key) {
            "Kafka-siste-aktivitet-melding mangler key."
        })

        /*kafkaRecordValue kan være null når produsenten sender tombstone i Kafka-verdien,
          som en indikator for at bruker ikke lenger er under oppfølging*/
        if (kafkaRecord == null || !oppfolgingRepository.erUnderOppfolgingOgErAktivIdent(kafkaKey)) {
            sisteAktivitetRepository.slettSisteAktivitet(kafkaKey)
            return
        }

        sisteAktivitetRepository.oppdaterSisteAktivitet(kafkaKey, kafkaRecord, kafkaRecordMetadata)
    }
}