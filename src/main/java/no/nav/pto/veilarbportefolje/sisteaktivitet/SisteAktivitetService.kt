package no.nav.pto.veilarbportefolje.sisteaktivitet

import no.nav.pto.veilarbportefolje.kafka.KafkaCommonNonKeyedConsumerService
import org.springframework.stereotype.Service

@Service
class SisteAktivitetService () : KafkaCommonNonKeyedConsumerService<SisteAktivitetMelding>() {

    public override fun behandleKafkaMeldingLogikk(kafkaRecordValue: SisteAktivitetMelding?) {
        TODO("Not yet implemented")
    }
}