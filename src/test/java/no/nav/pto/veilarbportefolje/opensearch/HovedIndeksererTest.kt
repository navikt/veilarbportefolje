package no.nav.pto.veilarbportefolje.opensearch

import io.getunleash.DefaultUnleash
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import no.nav.pto.veilarbportefolje.config.FeatureToggle
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyList
import org.mockito.Mockito.*
import java.util.*

class HovedIndeksererTest : EndToEndTest() {

    private val meterRegistry = SimpleMeterRegistry()
    private val opensearchIndexerMock = mock(OpensearchIndexer::class.java)
    private val adminServiceMock = mock(OpensearchAdminService::class.java)
    private val unleashMock = mock(DefaultUnleash::class.java)

    @Test
    fun `ny indeks skal ha hash av opensearch_settings i mapping _meta`() {
        val indeksHash = opensearchAdminService.hentSettingsHashForIndeks(BRUKERINDEKS_ALIAS)

        assertThat(indeksHash).contains(opensearchAdminService.hentGjeldendeSettingsHash())
    }

    @Test
    fun `skal indeksere på gjeldende indeks når settings er uendret`() {
        val hovedIndekserer = lagHovedIndekserer(indeksHash = Optional.of("ny-hash"))

        hovedIndekserer.hovedIndeksering()

        verify(opensearchIndexerMock).oppdaterAlleBrukereIOpensearch(anyList())
        verify(adminServiceMock, never()).opprettSkjultSkriveIndeksPaAlias()
    }

    @Test
    fun `skal indeksere på ny indeks når settings er endret`() {
        val hovedIndekserer = lagHovedIndekserer(indeksHash = Optional.of("gammel-hash"))

        hovedIndekserer.hovedIndeksering()

        verify(adminServiceMock).opprettSkjultSkriveIndeksPaAlias()
        verify(adminServiceMock).slettGammeltOgOppdaterNyttAlias("brukerindeks_gammel", "brukerindeks_ny")
        verify(opensearchIndexerMock, never()).oppdaterAlleBrukereIOpensearch(anyList())
    }

    @Test
    fun `skal indeksere på ny indeks når toggle for alias-indeksering er på`() {
        val hovedIndekserer = lagHovedIndekserer(indeksHash = Optional.of("ny-hash"), aliasToggle = true)

        hovedIndekserer.hovedIndeksering()

        verify(adminServiceMock).opprettSkjultSkriveIndeksPaAlias()
    }

    @Test
    fun `skal øke feilet-metrikk og kaste videre når indeksering på ny indeks feiler`() {
        val hovedIndekserer = lagHovedIndekserer(indeksHash = Optional.of("gammel-hash"))
        doThrow(RuntimeException("feil")).`when`(opensearchIndexerMock).batchIndeksering(anyList())

        assertThatThrownBy { hovedIndekserer.hovedIndeksering() }.isInstanceOf(RuntimeException::class.java)

        verify(adminServiceMock).slettIndex("brukerindeks_ny")
        assertThat(meterRegistry.get("veilarbportefolje.opensearch.ny_indeks.feilet").counter().count()).isEqualTo(1.0)
    }

    private fun lagHovedIndekserer(indeksHash: Optional<String>, aliasToggle: Boolean = false): HovedIndekserer {
        val oppfolgingRepository = mock(OppfolgingRepositoryV2::class.java)
        `when`(oppfolgingRepository.hentAlleGyldigeBrukereUnderOppfolging()).thenReturn(emptyList())
        `when`(unleashMock.isEnabled(FeatureToggle.ALIAS_INDEKSERING)).thenReturn(aliasToggle)
        `when`(adminServiceMock.hentBrukerIndex()).thenReturn("brukerindeks_gammel")
        `when`(adminServiceMock.hentSettingsHashForIndeks("brukerindeks_gammel")).thenReturn(indeksHash)
        `when`(adminServiceMock.hentGjeldendeSettingsHash()).thenReturn("ny-hash")
        `when`(adminServiceMock.opprettSkjultSkriveIndeksPaAlias()).thenReturn("brukerindeks_ny")

        return HovedIndekserer(
            opensearchIndexerMock,
            adminServiceMock,
            oppfolgingRepository,
            unleashMock,
            meterRegistry
        )
    }
}
