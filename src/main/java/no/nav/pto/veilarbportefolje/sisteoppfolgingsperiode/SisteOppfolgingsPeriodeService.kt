package no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordConsumerService
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingAvsluttetService
import no.nav.pto.veilarbportefolje.util.SecureLog
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.ZonedDateTime

@Service
class SisteOppfolgingsPeriodeService(
    val sisteOppfolgingsPeriodeRepository: SisteOppfolgingsPeriodeRepository,
    val oppfolgingAvsluttetService: OppfolgingAvsluttetService
) : KafkaRecordConsumerService<SisteOppfolgingsPeriodeDTO>() {
    private val log = LoggerFactory.getLogger(SisteOppfolgingsPeriodeService::class.java)

    public override fun behandleKafkaMeldingMedMetadata(
        kafkaRecord: SisteOppfolgingsPeriodeDTO,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        if (kafkaRecord.aktorId.isEmpty()) {
            log.warn("Ugyldig kafka-record for siste oppfolging periode med oppfolgingsperiodeUuid: " + kafkaRecord.oppfolgingsperiodeUuid)
            return
        }

        when (kafkaRecord) {
            is StartOppfolgingsperiodeDTO -> {
                sisteOppfolgingsPeriodeRepository.oppdaterOppfolgingsperiode(kafkaRecord, kafkaRecordMetadata)
            }

            is EndreOppfolgingsKontorDTO -> {
                sisteOppfolgingsPeriodeRepository.oppdaterOppfolgingsKontor(kafkaRecord, kafkaRecordMetadata)
            }

            is AvsluttetOppfolgingsperiodeDTO -> {
                val startTidspunkt = ZonedDateTime.parse(kafkaRecord.startTidspunkt)
                val sluttTidspunkt = ZonedDateTime.parse(kafkaRecord.sluttTidspunkt)

                if (startTidspunkt.isAfter(sluttTidspunkt)) {
                    log.error("Ugyldig start/slutt dato for siste oppfolging periode på bruker: " + kafkaRecord.aktorId)
                    return
                }
                oppfolgingAvsluttetService.behandleAvsluttOppfolgingsperiode(
                    AktorId.of(kafkaRecord.aktorId),
                    sluttTidspunkt
                )
            }
        }
    }
}