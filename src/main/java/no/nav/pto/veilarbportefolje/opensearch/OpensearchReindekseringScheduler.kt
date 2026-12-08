package no.nav.pto.veilarbportefolje.opensearch

import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import no.nav.common.job.leader_election.LeaderElectionClient
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * Kjører automatisk hovedindeksering på ny indeks (nytt alias) når `opensearch_settings.json` er endret.
 *
 * Ved opprettelse av indeks lagres en SHA-256-hash av `opensearch_settings.json` i `mappings._meta.settings_hash`.
 * Hver kveld kl. 20:00 sammenlignes hashen på gjeldende indeks med hashen av settings-filen i deployet versjon.
 * Er de ulike (eller mangler hash), opprettes ny indeks, alle brukere indekseres, og gammel indeks slettes.
 *
 * Feiler jobben, økes metrikken `veilarbportefolje_opensearch_ny_indeks_feilet_total`, som det er satt opp alert på.
 */
@Component
class OpensearchReindekseringScheduler(
    private val opensearchAdminService: OpensearchAdminService,
    private val hovedIndekserer: HovedIndekserer,
    private val oppfolgingRepositoryV2: OppfolgingRepositoryV2,
    private val leaderElectionClient: LeaderElectionClient,
    meterRegistry: MeterRegistry,
) {
    private val logger = LoggerFactory.getLogger(OpensearchReindekseringScheduler::class.java)

    private val feiletTeller: Counter = Counter.builder("veilarbportefolje.opensearch.ny_indeks.feilet")
        .description("Antall ganger automatisk opprettelse av ny OpenSearch-indeks har feilet")
        .register(meterRegistry)

    @Scheduled(cron = "0 0 20 * * *", zone = "Europe/Oslo")
    fun reindekserVedEndredeSettings() {
        if (!leaderElectionClient.isLeader) return

        try {
            val gjeldendeIndeks = opensearchAdminService.hentBrukerIndex()
            val gjeldendeIndeksHash = opensearchAdminService.hentSettingsHashForIndeks(gjeldendeIndeks).orElse(null)
            val settingsHashFraOpensearchSettingsFil = opensearchAdminService.hentGjeldendeSettingsHash()

            if (gjeldendeIndeksHash == settingsHashFraOpensearchSettingsFil) {
                return
            }

            logger.info("OpenSearch settings er endret (indeks: $gjeldendeIndeksHash, fil: $settingsHashFraOpensearchSettingsFil). Starter reindeksering på ny indeks")
            val brukere = oppfolgingRepositoryV2.hentAlleGyldigeBrukereUnderOppfolging()
            hovedIndekserer.aliasBasertHovedIndeksering(brukere)
            logger.info("Ferdig med automatisk reindeksering etter endrede OpenSearch settings")
        } catch (e: Exception) {
            feiletTeller.increment()
            logger.error("Feil under automatisk reindeksering etter endrede OpenSearch settings", e)
        }
    }
}
