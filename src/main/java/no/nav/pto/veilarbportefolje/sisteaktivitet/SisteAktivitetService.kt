package no.nav.pto.veilarbportefolje.sisteaktivitet

import no.nav.pto.veilarbportefolje.kafka.KafkaCommonNonKeyedConsumerService
import org.springframework.stereotype.Service

@Service
class SisteAktivitetService () : KafkaCommonNonKeyedConsumerService<SisteOppfolgingsAktivitetMelding>() {

    public override fun behandleKafkaMeldingLogikk(kafkaRecordValue: SisteOppfolgingsAktivitetMelding?) {
        TODO("Not yet implemented")
    }
}