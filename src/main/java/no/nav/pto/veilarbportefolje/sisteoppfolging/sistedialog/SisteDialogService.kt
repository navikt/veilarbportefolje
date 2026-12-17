package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordConsumerService
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexer
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import no.nav.pto.veilarbportefolje.util.SecureLog.secureLog
import org.springframework.stereotype.Service

@Service
class SisteDialogService (
    private val sisteDialogRepository: SisteDialogRepository,
    private val oppfolgingRepository: OppfolgingRepositoryV2,
    private val opensearchIndexer: OpensearchIndexer,
) : KafkaRecordConsumerService<SisteDialogMeldingDTO?>() {

    override fun behandleKafkaMeldingMedMetadata(
        kafkaRecordValue: SisteDialogMeldingDTO?,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        val kafkaKey = AktorId.of(requireNotNull(kafkaRecordMetadata.key) {
            "Kafka-siste-dialog-melding mangler key."
        })

        /*kafkaRecordValue kan være null når produsenten sender tombstone i Kafka-verdien,
          som en indikator for at bruker ikke lenger er under oppfølging*/
        if (kafkaRecordValue == null) {
            secureLog.info("Fikk tombstone for aktor_id: {}. Sletter siste dialog for bruker.", kafkaKey.get())
            sisteDialogRepository.slettSisteDialog(kafkaKey)
            opensearchIndexer.indekser(kafkaKey)
            return
        }

        if(!oppfolgingRepository.erUnderOppfolgingOgErAktivIdent(kafkaKey)) {
            secureLog.info("Bruker med aktor_id: {} er ikke under oppfølging eller er ikke aktiv ident. Sletter siste dialog for bruker.", kafkaKey.get())
            sisteDialogRepository.slettSisteDialog(kafkaKey)
            opensearchIndexer.indekser(kafkaKey)
            return
        }

        sisteDialogRepository.oppdaterSisteDialog(kafkaKey, kafkaRecordValue, kafkaRecordMetadata)
        opensearchIndexer.indekser(kafkaKey)
    }
}