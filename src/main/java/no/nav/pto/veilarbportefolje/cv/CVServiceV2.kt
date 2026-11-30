package no.nav.pto.veilarbportefolje.cv

import no.nav.arbeid.cv.avro.Melding
import no.nav.arbeid.cv.avro.Meldingstype
import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.kafka.KafkaCommonNonKeyedConsumerService
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexerPaDatafelt
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository
import no.nav.pto.veilarbportefolje.util.SecureLog.secureLog
import org.springframework.stereotype.Service
import java.sql.Timestamp
import java.util.*

@Service
class CVServiceV2(
    private val opensearchIndexerPaDatafelt: OpensearchIndexerPaDatafelt,
    private val cvRepositoryV2: CVRepositoryV2,
    private val pdlIdentRepository: PdlIdentRepository,
) : KafkaCommonNonKeyedConsumerService<Melding>() {

    public override fun behandleKafkaMeldingLogikk(kafkaMelding: Melding) {
        val aktoerId = AktorId.of(kafkaMelding.aktoerId.toString())
        val fnr = pdlIdentRepository.hentFnrForAktivBruker(aktoerId)
        val erMeldingstypeEndreEllerOpprett = erMeldingstypeEndreEllerOpprett(kafkaMelding)

        if (fnr == null) {
            secureLog.info("Bruker med aktoerid {} er ikke aktiv. FNR ikke funnet. Forkaster cv-kafkamelding", aktoerId)
            return
        }

        val alleFnrIdenter = hentAlleFnrIdenterForBruker(fnr)
        if (erMeldingstypeEndreEllerOpprett) {
            val cvSistEndret = kafkaMelding.endreCv?.cv?.sistEndret?.let { Timestamp.from(it) }
            secureLog.info(
                "Oppdater CV eksisterer i BRUKER_REGISTRERT_CV tabell for bruker med aktoerid: {}, eksisterer: {}",
                aktoerId.get(), true
            )
            slettCvRegistrert(alleFnrIdenter.filter { it != fnr })
            cvRepositoryV2.upsertCvRegistrert(fnr, cvSistEndret, true)
        } else {
            secureLog.info("Slett CV eksisterer fra BRUKER_REGISTRERT_CV for bruker med aktoerid: {}", aktoerId.get())
            slettCvRegistrert(alleFnrIdenter)
        }
        opensearchIndexerPaDatafelt.updateCvEksisterer(aktoerId, erMeldingstypeEndreEllerOpprett)
    }

    fun slettCvDataVedAvsluttOppfolging(aktorId: AktorId, maybeFnr: Optional<Fnr>) {
        if (maybeFnr.isEmpty) {
            secureLog.warn(
                "Kunne ikke slette CV-data for bruker med Aktør-ID ${aktorId.get()}. Årsak: fødselsnummer-parameter var tom."
            )
            return
        }

        try {
            slettCvRegistrert(hentAlleFnrIdenterForBruker(maybeFnr.get()))
        } catch (e: Exception) {
            secureLog.error("Feil ved sletting av CV-data for bruker med fnr: ${maybeFnr.get()}", e)
        }
    }

    private fun slettCvRegistrert(fnrIdenter: List<Fnr>) {
        val slettedeFnr = cvRepositoryV2.slettCvRegistrert(fnrIdenter)
        if (slettedeFnr.isNotEmpty()) {
            secureLog.info(
                "Slettet {} rad(er) fra BRUKER_REGISTRERT_CV for bruker med fnr: {}",
                slettedeFnr.size, slettedeFnr
            )
        }
    }

    private fun erMeldingstypeEndreEllerOpprett(melding: Melding): Boolean =
        melding.meldingstype == Meldingstype.ENDRE || melding.meldingstype == Meldingstype.OPPRETT

    private fun hentAlleFnrIdenterForBruker(fnr: Fnr): List<Fnr> =
        (pdlIdentRepository.hentFnrIdenterForBruker(fnr.get()).identer() + fnr.get())
            .distinct()
            .map { Fnr.of(it) }
}
