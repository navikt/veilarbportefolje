package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordConsumerService
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexer
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import no.nav.pto.veilarbportefolje.util.SecureLog.secureLog
import org.springframework.stereotype.Service

@Service
class SisteAktivitetService (
    private val sisteAktivitetRepository: SisteAktivitetRepository,
    private val oppfolgingRepository: OppfolgingRepositoryV2,
    private val opensearchIndexer: OpensearchIndexer,
) : KafkaRecordConsumerService<SisteAktivitetMeldingDTO?>() {

    override fun behandleKafkaMeldingMedMetadata(
        kafkaRecordValue: SisteAktivitetMeldingDTO?,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        val kafkaKey = AktorId.of(requireNotNull(kafkaRecordMetadata.key) {
            "Kafka-siste-aktivitet-melding mangler key."
        })

        /*kafkaRecordValue kan være null når produsenten sender tombstone i Kafka-verdien,
          som en indikator for at bruker ikke lenger er under oppfølging*/
        if (kafkaRecordValue == null) {
            secureLog.info("Fikk tombstone for aktor_id: {}. Sletter siste aktivitet for bruker.", kafkaKey.get())
            sisteAktivitetRepository.slettSisteAktivitet(kafkaKey)
            opensearchIndexer.indekser(kafkaKey)
            return
        }

        if(!oppfolgingRepository.erUnderOppfolgingOgErAktivIdent(kafkaKey)) {
            secureLog.info("Bruker med aktor_id: {} er ikke under oppfølging eller er ikke aktiv ident. Sletter siste aktivitet for bruker.", kafkaKey.get())
            sisteAktivitetRepository.slettSisteAktivitet(kafkaKey)
            opensearchIndexer.indekser(kafkaKey)
            return
        }

        sisteAktivitetRepository.oppdaterSisteAktivitet(kafkaKey, kafkaRecordValue, kafkaRecordMetadata)
        opensearchIndexer.indekser(kafkaKey)
    }
}