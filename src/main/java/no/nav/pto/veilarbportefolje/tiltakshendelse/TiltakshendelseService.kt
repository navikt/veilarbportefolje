package no.nav.pto.veilarbportefolje.tiltakshendelse

import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.kafka.KafkaCommonNonKeyedConsumerService
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexerPaDatafelt
import no.nav.pto.veilarbportefolje.service.BrukerServiceV2
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakshendelse
import no.nav.pto.veilarbportefolje.tiltakshendelse.dto.input.KafkaTiltakshendelse
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class TiltakshendelseService(
    private val repository: TiltakshendelseRepository,
    private val brukerServiceV2: BrukerServiceV2,
    private val opensearchIndexerPaDatafelt: OpensearchIndexerPaDatafelt
) : KafkaCommonNonKeyedConsumerService<KafkaTiltakshendelse>() {

    public override fun behandleKafkaMeldingLogikk(tiltakshendelseData: KafkaTiltakshendelse) {
        val id: UUID = requireNotNull(tiltakshendelseData.id()) { "Tiltakshendelse mangler id" }
        val fnr: Fnr = requireNotNull(tiltakshendelseData.fnr()) { "Tiltakshendelse med id $id mangler fnr" }

        val aktorId: AktorId = brukerServiceV2.hentAktorId(fnr).orElse(null)
            ?: throw RuntimeException("Kunne ikke hente aktørid for fnr")

        if (tiltakshendelseData.aktiv() == true) {
            behandleAktivHendelse(tiltakshendelseData, aktorId)
        } else {
            behandleInaktivHendelse(id, fnr, aktorId)
        }
    }

    private fun behandleAktivHendelse(tiltakshendelseData: KafkaTiltakshendelse, aktorId: AktorId) {
        val erEldsteTiltakshendelse = repository.tryLagreTiltakshendelseOgSjekkOmDenErEldst(tiltakshendelseData)

        if (erEldsteTiltakshendelse) {
            opensearchIndexerPaDatafelt.updateTiltakshendelse(
                aktorId,
                KafkaTiltakshendelse.mapTilTiltakshendelse(tiltakshendelseData)
            )
        }
    }

    private fun behandleInaktivHendelse(id: UUID, fnr: Fnr, aktorId: AktorId) {
        val eldsteTiltakshendelse: Tiltakshendelse? = repository.slettTiltakshendelseOgHentEldste(id, fnr)

        if (eldsteTiltakshendelse != null) {
            opensearchIndexerPaDatafelt.updateTiltakshendelse(aktorId, eldsteTiltakshendelse)
        } else {
            opensearchIndexerPaDatafelt.slettTiltakshendelse(aktorId)
        }
    }
}
