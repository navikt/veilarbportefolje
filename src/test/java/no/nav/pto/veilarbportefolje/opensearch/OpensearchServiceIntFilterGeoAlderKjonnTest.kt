package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.domene.Kjonn
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class OpensearchServiceIntFilterGeoAlderKjonnTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    private lateinit var enhet: String

    @BeforeEach
    fun setup() {
        enhet = randomNavKontor().value
    }

    @Test
    fun `skal filtrere paa fodselsdag i maaneden`() {
        val fodtSyvende = lagBruker(enhet) { fodselsdag_i_mnd = 7 }
        val fodtNiende = lagBruker(enhet) { fodselsdag_i_mnd = 9 }
        skrivTilIndeksOgRefresh(fodtSyvende, fodtNiende)

        assertTreff(hentTreff(getFiltervalgDefaults().copy(fodselsdagIMnd = listOf("7"))), fodtSyvende)
    }

    @Test
    fun `skal filtrere paa kjonn`() {
        val mann = lagBruker(enhet) { kjonn = "M" }
        val kvinne = lagBruker(enhet) { kjonn = "K" }
        skrivTilIndeksOgRefresh(mann, kvinne)

        assertTreff(hentTreff(getFiltervalgDefaults().copy(kjonn = Kjonn.K)), kvinne)
        assertTreff(hentTreff(getFiltervalgDefaults().copy(kjonn = Kjonn.M)), mann)
    }

    @Test
    fun `skal filtrere paa tolkebehov og tolkespraak`() {
        val talespraakJapansk = lagBruker(enhet) { talespraaktolk = "JPN" }
        val taleOgTegnspraakSvensk = lagBruker(enhet) { talespraaktolk = "SWE"; tegnspraaktolk = "SWE" }
        val tegnspraakNorsk = lagBruker(enhet) { tegnspraaktolk = "NB" }
        val utenTolkebehov = lagBruker(enhet)
        val tomtTolkebehov = lagBruker(enhet) { talespraaktolk = ""; tegnspraaktolk = "" }
        skrivTilIndeksOgRefresh(talespraakJapansk, taleOgTegnspraakSvensk, tegnspraakNorsk, utenTolkebehov, tomtTolkebehov)

        fun tolkefilter(vararg tolkebehov: String, spraak: List<String> = emptyList()) = hentTreff(
            getFiltervalgDefaults().copy(tolkebehov = tolkebehov.toList(), tolkBehovSpraak = spraak)
        )

        assertTreff(tolkefilter(TALESPRAAKTOLK), talespraakJapansk, taleOgTegnspraakSvensk)
        assertTreff(tolkefilter(TEGNSPRAAKTOLK), taleOgTegnspraakSvensk, tegnspraakNorsk)
        assertTreff(
            tolkefilter(TALESPRAAKTOLK, TEGNSPRAAKTOLK),
            talespraakJapansk,
            taleOgTegnspraakSvensk,
            tegnspraakNorsk
        )
        assertTreff(tolkefilter(TALESPRAAKTOLK, TEGNSPRAAKTOLK, spraak = listOf("JPN")), talespraakJapansk)
        assertTreff(tolkefilter(spraak = listOf("JPN")), talespraakJapansk)
    }

    @Test
    fun `skal filtrere paa landgruppe og foedeland`() {
        val norge = lagBruker(enhet) { foedeland = "NOR"; landgruppe = "1" }
        val estland = lagBruker(enhet) { foedeland = "EST"; landgruppe = "2" }
        val aserbadsjan = lagBruker(enhet) { foedeland = "AZE"; landgruppe = "3" }
        val singapore = lagBruker(enhet) { foedeland = "SGP"; landgruppe = "3" }
        val ukjentLandgruppe = lagBruker(enhet)
        skrivTilIndeksOgRefresh(norge, estland, aserbadsjan, singapore, ukjentLandgruppe)

        fun landgruppefilter(vararg landgrupper: String) =
            hentTreff(getFiltervalgDefaults().copy(landgruppe = landgrupper.toList()))

        assertTreff(landgruppefilter("LANDGRUPPE_3"), aserbadsjan, singapore)
        assertTreff(landgruppefilter("LANDGRUPPE_UKJENT"), ukjentLandgruppe)
        assertTreff(landgruppefilter("LANDGRUPPE_UKJENT", "LANDGRUPPE_3"), ukjentLandgruppe, aserbadsjan, singapore)
        assertTreff(hentTreff(getFiltervalgDefaults().copy(foedeland = listOf("NOR"))), norge)
    }

    @Test
    fun `skal filtrere paa geografisk bosted med kommunenummer og bydelsnummer`() {
        val kommune10Bydel1222 = lagBruker(enhet) { kommunenummer = "10"; bydelsnummer = "1222" }
        val kommune12Bydel1233 = lagBruker(enhet) { kommunenummer = "12"; bydelsnummer = "1233" }
        val kommune12Bydel1234 = lagBruker(enhet) { kommunenummer = "12"; bydelsnummer = "1234" }
        val kommune10Bydel1010 = lagBruker(enhet) { kommunenummer = "10"; bydelsnummer = "1010" }
        val ukjentBosted = lagBruker(enhet)
        skrivTilIndeksOgRefresh(kommune10Bydel1222, kommune12Bydel1233, kommune12Bydel1234, kommune10Bydel1010, ukjentBosted)

        fun bostedfilter(vararg bosted: String) =
            hentTreff(getFiltervalgDefaults().copy(geografiskBosted = bosted.toList()))

        assertTreff(bostedfilter("10"), kommune10Bydel1222, kommune10Bydel1010)
        assertTreff(bostedfilter("1233"), kommune12Bydel1233)
        assertTreff(bostedfilter("10", "1233"), kommune10Bydel1222, kommune10Bydel1010, kommune12Bydel1233)
    }

    private fun hentTreff(filtervalg: Filtervalg) = opensearchService.hentTreffForFiltervalg(enhet, filtervalg)

    companion object {
        private const val TALESPRAAKTOLK = "TALESPRAAKTOLK"
        private const val TEGNSPRAAKTOLK = "TEGNSPRAAKTOLK"
    }
}
