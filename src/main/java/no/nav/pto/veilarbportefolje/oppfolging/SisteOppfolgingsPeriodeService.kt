package no.nav.pto.veilarbportefolje.oppfolging

import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordConsumerService
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.oppfolging.dto.AvsluttetOppfolgingsperiodeDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.OppfolgingsKontorEndretDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.SisteOppfolgingsperiodeDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.StartOppfolgingsperiodeDTO
import no.nav.pto.veilarbportefolje.util.SecureLog
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.ZonedDateTime

@Service
class SisteOppfolgingsPeriodeService(
    val oppfolgingStartetService: OppfolgingStartetService,
    val oppfolgingAvsluttetService: OppfolgingAvsluttetService
) : KafkaRecordConsumerService<SisteOppfolgingsperiodeDTO>() {
    private val log = LoggerFactory.getLogger(OppfolgingPeriodeService::class.java)

    public override fun behandleKafkaMeldingMedMetadata(
        kafkaRecord: SisteOppfolgingsperiodeDTO,
        kafkaRecordMetadata: KafkaRecordMetadata
    ) {
        if (kafkaRecord.aktorId.isEmpty()) {
            log.warn("Ugyldig kafka-record for siste oppfolging periode med oppfolgingsperiodeUuid: " + kafkaRecord.oppfolgingsperiodeUuid.toString())
            return
        }

        when (kafkaRecord) {
            is StartOppfolgingsperiodeDTO -> {
                oppfolgingStartetService.behandleOppfolgingStartetMelding(
                    kafkaRecord,
                    kafkaRecordMetadata
                )
            }

            is OppfolgingsKontorEndretDTO -> {
                oppfolgingStartetService.behandleOppfolgingsKontorEndretMelding(
                    kafkaRecord,
                    kafkaRecordMetadata
                )
            }

            is AvsluttetOppfolgingsperiodeDTO -> {
                val startTidspunkt = ZonedDateTime.parse(kafkaRecord.startTidspunkt)
                val sluttTidspunkt = ZonedDateTime.parse(kafkaRecord.sluttTidspunkt)

                if (startTidspunkt.isAfter(sluttTidspunkt)) {
                    log.error("Ugyldig start/slutt dato for siste oppfolging periode på bruker: " + kafkaRecord.aktorId)
                    return
                }
                SecureLog.secureLog.info(
                    "Avslutter oppfolging for bruker med aktor_id: {} og oppfolgingperiode_id: {}",
                    kafkaRecord.aktorId,
                    kafkaRecord.oppfolgingsperiodeUuid
                )
                oppfolgingAvsluttetService.behandleAvsluttOppfolgingsperiode(
                    AktorId.of(kafkaRecord.aktorId),
                    sluttTidspunkt
                )
            }
        }
    }
}
