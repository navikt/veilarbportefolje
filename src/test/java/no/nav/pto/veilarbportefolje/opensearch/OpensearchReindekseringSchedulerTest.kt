package no.nav.pto.veilarbportefolje.opensearch

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import no.nav.common.job.leader_election.LeaderElectionClient
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyList
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.util.Optional

class OpensearchReindekseringSchedulerTest : EndToEndTest() {

    private val meterRegistry = SimpleMeterRegistry()

    @Test
    fun `ny indeks skal ha hash av opensearch_settings i mapping _meta`() {
        val indeksHash = opensearchAdminService.hentSettingsHashForIndeks(BRUKERINDEKS_ALIAS)

        assertThat(indeksHash).contains(opensearchAdminService.hentGjeldendeSettingsHash())
    }

    @Test
    fun `skal reindeksere når hash på indeks avviker fra settings-filen`() {
        val (scheduler, adminService, hovedIndekserer) = lagScheduler(indeksHash = Optional.of("gammel-hash"))

        scheduler.reindekserVedEndredeSettings()

        verify(hovedIndekserer).aliasBasertHovedIndeksering(anyList())
        verify(adminService).hentGjeldendeSettingsHash()
    }

    @Test
    fun `skal ikke reindeksere når hash er uendret`() {
        val (scheduler, _, hovedIndekserer) = lagScheduler(indeksHash = Optional.of("ny-hash"))

        scheduler.reindekserVedEndredeSettings()

        verify(hovedIndekserer, never()).aliasBasertHovedIndeksering(anyList())
        assertThat(feiletTeller()).isEqualTo(0.0)
    }

    @Test
    fun `skal øke feilet-metrikk når ny indeks feiler`() {
        val (scheduler, _, hovedIndekserer) = lagScheduler(indeksHash = Optional.of("gammel-hash"))
        doThrow(RuntimeException("Hovedindeksering: ble ikke fullført"))
            .`when`(hovedIndekserer).aliasBasertHovedIndeksering(anyList())

        scheduler.reindekserVedEndredeSettings()

        assertThat(feiletTeller()).isEqualTo(1.0)
    }

    private fun feiletTeller(): Double =
        meterRegistry.get("veilarbportefolje.opensearch.ny_indeks.feilet").counter().count()

    private fun lagScheduler(
        indeksHash: Optional<String>,
        erLeader: Boolean = true,
    ): Triple<OpensearchReindekseringScheduler, OpensearchAdminService, HovedIndekserer> {
        val adminService = mock(OpensearchAdminService::class.java)
        val hovedIndekserer = mock(HovedIndekserer::class.java)
        val oppfolgingRepository = mock(OppfolgingRepositoryV2::class.java)
        val leaderElectionClient = mock(LeaderElectionClient::class.java)

        `when`(leaderElectionClient.isLeader).thenReturn(erLeader)
        `when`(adminService.hentBrukerIndex()).thenReturn("brukerindeks_20261208_2000")
        `when`(adminService.hentSettingsHashForIndeks("brukerindeks_20261208_2000")).thenReturn(indeksHash)
        `when`(adminService.hentGjeldendeSettingsHash()).thenReturn("ny-hash")
        `when`(oppfolgingRepository.hentAlleGyldigeBrukereUnderOppfolging()).thenReturn(emptyList())

        val scheduler = OpensearchReindekseringScheduler(
            adminService,
            hovedIndekserer,
            oppfolgingRepository,
            leaderElectionClient,
            meterRegistry
        )
        return Triple(scheduler, adminService, hovedIndekserer)
    }
}
