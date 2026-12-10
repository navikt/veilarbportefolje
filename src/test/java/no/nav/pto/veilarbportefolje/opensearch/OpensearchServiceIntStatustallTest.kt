package no.nav.pto.veilarbportefolje.opensearch

import no.nav.common.types.identer.EnhetId
import no.nav.pto.veilarbportefolje.client.VeilarbVeilederClient
import no.nav.pto.veilarbportefolje.domene.Statustall
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.opensearch.domene.StatustallResponse.StatustallAggregationKey
import no.nav.pto.veilarbportefolje.util.DateUtils.toIsoUTC
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doReturn
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDateTime

class OpensearchServiceIntStatustallTest @Autowired constructor(
    private val opensearchService: OpensearchService,
    private val veilarbVeilederClient: VeilarbVeilederClient,
) : EndToEndTest() {

    @Test
    fun `statustall skal telle alle brukere uavhengig av diskresjonskode og skjerming`() {
        val enhet = randomNavKontor().value
        val veileder = randomVeilederId().value!!
        val annenVeileder = randomVeilederId().value!!
        doReturn(listOf(veileder, annenVeileder)).`when`(veilarbVeilederClient).hentVeilederePaaEnhet(EnhetId.of(enhet))

        val skjerminger: List<PortefoljebrukerOpensearchModell.() -> Unit> = listOf(
            {},
            { diskresjonskode = "6" },
            { diskresjonskode = "7" },
            { egen_ansatt = true },
            { diskresjonskode = "7"; egen_ansatt = true },
        )
        val brukere = skjerminger.flatMap { skjerming ->
            listOf(
                lagBruker(enhet, oppsett = skjerming),
                lagBruker(enhet, veileder) { skjerming(); venterpasvarfranav = toIsoUTC(LocalDateTime.now()) },
                lagBruker(enhet, annenVeileder, skjerming),
            )
        }
        skrivTilIndeksOgRefresh(brukere)

        val veilederStatustall = opensearchService.hentStatustallForVeilederPortefolje(veileder, enhet)
        assertThat(veilederStatustall.totalt).isEqualTo(5)
        assertThat(veilederStatustall.venterPaSvarFraNAV).isEqualTo(5)

        val enhetStatustall = opensearchService.hentStatusTallForEnhetPortefolje(enhet)
        assertThat(enhetStatustall.totalt).isEqualTo(15)
        assertThat(enhetStatustall.venterPaSvarFraNAV).isEqualTo(5)
        assertThat(enhetStatustall.ufordelteBrukere).isEqualTo(5)
    }

    @Test
    fun `alle aggregeringsnokler skal ha et tilsvarende felt i Statustall`() {
        assertThat(Statustall::class.java.declaredFields.map { it.name })
            .containsAll(StatustallAggregationKey.entries.map { it.key })
    }
}
