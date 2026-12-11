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
) : KafkaRecordConsumerService<SisteOppfolgingsPeriodeDTO?>() {
    private val log = LoggerFactory.getLogger(SisteOppfolgingsPeriodeService::class.java)

    public override fun behandleKafkaMeldingMedMetadata(
        kafkaRecordValue: SisteOppfolgingsPeriodeDTO?,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        if (kafkaRecordValue == null) {
            log.warn("Motatt kafka-record med null verdi for siste-oppfølgingsperiode. Ignorerer meldingen  med nøkkelen: {}.", kafkaRecordMetadata.key)
            return
        }

        if (kafkaRecordValue.aktorId.isEmpty()) {
            log.warn("Ugyldig kafka-record for siste oppfolging periode med oppfolgingsperiodeUuid: {}", kafkaRecordValue.oppfolgingsperiodeUuid)
            return
        }

        when (kafkaRecordValue) {
            is StartOppfolgingsperiodeDTO -> {
                sisteOppfolgingsPeriodeRepository.oppdaterOppfolgingsperiode(kafkaRecordValue, kafkaRecordMetadata)
            }

            is EndreOppfolgingsKontorDTO -> {
                sisteOppfolgingsPeriodeRepository.oppdaterOppfolgingsKontor(kafkaRecordValue, kafkaRecordMetadata)
            }

            is AvsluttetOppfolgingsperiodeDTO -> {
                val startTidspunkt = ZonedDateTime.parse(kafkaRecordValue.startTidspunkt)
                val sluttTidspunkt = ZonedDateTime.parse(kafkaRecordValue.sluttTidspunkt)

                if (startTidspunkt.isAfter(sluttTidspunkt)) {
                    log.error("Ugyldig start/slutt dato for siste oppfolging periode på bruker: {}", kafkaRecordValue.aktorId)
                    return
                }
                oppfolgingAvsluttetService.behandleAvsluttOppfolgingsperiode(
                    AktorId.of(kafkaRecordValue.aktorId),
                    sluttTidspunkt
                )
            }
        }
    }
}