package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.domene.filtervalg.ArbeidssokerregisteretFilter
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.ArbeidssoekerregisteretForOpensearch
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDate

class OpensearchServiceIntArbeidssoekerregisteretTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    @Test
    fun skal_filtrere_paa_aktiv_periode_i_arbeidssoekerregisteret() {
        val enhet = randomNavKontor().value
        val veileder = randomVeilederId().value!!
        val aktivPeriode = lagBruker(enhet, veileder) {
            arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(
                periodeStartDato = LocalDate.now().minusMonths(2)
            )
        }
        val avsluttetPeriode = lagBruker(enhet, veileder) {
            arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(
                periodeStartDato = LocalDate.now().minusMonths(2),
                periodeAvsluttetDato = LocalDate.now().minusDays(3)
            )
        }
        val ingenPeriode = lagBruker(enhet, veileder)
        skrivTilIndeksOgRefresh(aktivPeriode, avsluttetPeriode, ingenPeriode)

        fun hent(filter: ArbeidssokerregisteretFilter?) = opensearchService.hentTreffForFiltervalg(
            enhet,
            getFiltervalgDefaults().copy(arbeidssoekerregisteret = filter),
            veileder
        )

        assertTreff(hent(ArbeidssokerregisteretFilter.HAR_AKTIV_PERIODE_I_ARBEIDSSOEKERREGISTERET), aktivPeriode)
        assertTreff(
            hent(ArbeidssokerregisteretFilter.HAR_IKKE_AKTIV_PERIODE_I_ARBEIDSSOEKERREGISTERET),
            avsluttetPeriode,
            ingenPeriode
        )
        assertTreff(hent(null), aktivPeriode, avsluttetPeriode, ingenPeriode)
    }
}
