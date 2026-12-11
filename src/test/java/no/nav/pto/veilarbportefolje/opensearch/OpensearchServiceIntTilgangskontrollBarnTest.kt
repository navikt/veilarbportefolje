package no.nav.pto.veilarbportefolje.opensearch

import no.nav.poao_tilgang.client.Decision
import no.nav.poao_tilgang.client.Decision.Deny
import no.nav.poao_tilgang.client.Decision.Permit
import no.nav.pto.veilarbportefolje.auth.PoaoTilgangWrapper
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.filtervalg.BarnUnder18Aar
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.opensearch.OpensearchServiceIntTilgangskontrollBarnTest.Testbruker.*
import no.nav.pto.veilarbportefolje.persononinfo.barnUnder18Aar.BarnUnder18AarData
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import java.util.*

class OpensearchServiceIntTilgangskontrollBarnTest @Autowired constructor(
    private val opensearchService: OpensearchService,
    private val poaoTilgangWrapper: PoaoTilgangWrapper,
) : EndToEndTest() {

    @ParameterizedTest(name = "{0}")
    @MethodSource("barnefiltre")
    fun `barnefilter skal kun treffe barn veileder har tilgang til`(case: Barncase) {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode6()).thenReturn(tilgang(case.tilgang.kode6))
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode7()).thenReturn(tilgang(case.tilgang.kode7))

        val enhet = randomNavKontor().value
        val brukere = Testbruker.entries.associateWith { lagBruker(enhet) { barn_under_18_aar = it.barn } }
        skrivTilIndeksOgRefresh(brukere.values.toList())

        assertTreff(opensearchService.hentTreffForFiltervalg(enhet, case.filtervalg), case.forventet.map(brukere::getValue))
    }

    @Test
    fun `hentBrukere skal fjerne barn veileder ikke har tilgang til fra frontendmodellen`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode6()).thenReturn(tilgang(false))
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode7()).thenReturn(tilgang(true))

        val enhet = randomNavKontor().value
        val bruker = lagBruker(enhet) {
            barn_under_18_aar = listOf(barn(8), barn(5, "6"), barn(4, "7"), barn(3, "19"))
        }
        skrivTilIndeksOgRefresh(listOf(bruker))

        val resultat = opensearchService.hentBrukere(
            enhet,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            harBarn,
            null,
            null
        )

        assertThat(resultat.brukere.single().barnUnder18AarData).containsExactlyInAnyOrder(barn(8), barn(4, "7"))
    }

    private fun tilgang(harTilgang: Boolean): Decision = if (harTilgang) Permit else Deny("", "")

    enum class Tilgang(val kode6: Boolean, val kode7: Boolean) {
        INGEN(false, false),
        KODE_6(true, false),
        KODE_7(false, true),
        KODE_6_OG_7(true, true),
    }

    enum class Testbruker(val barn: List<BarnUnder18AarData>?) {
        BARN_UTEN_KODE(listOf(barn(8))),
        SMABARN_UTEN_KODE(listOf(barn(2), barn(12))),
        BARN_KODE_6_OG_7(listOf(barn(1, "6"), barn(12, "7"))),
        BARN_KODE_7_6_OG_UTEN(listOf(barn(1, "7"), barn(12, "6"), barn(12))),
        BARN_KODE_7_OG_UTEN(listOf(barn(5, "7"), barn(11))),
        BARN_KUN_KODE_7(listOf(barn(5, "7"), barn(11, "7"))),
        BARN_KUN_KODE_6(listOf(barn(5, "6"), barn(11, "6"))),
        BARN_KODE_19(listOf(barn(5, "19"), barn(3, "19"))),
        TOM_BARNLISTE(emptyList()),
        UTEN_BARNLISTE(null),
    }

    class Barncase(
        val tilgang: Tilgang,
        private val filternavn: String,
        val filtervalg: Filtervalg,
        vararg forventet: Testbruker,
    ) {
        val forventet = forventet.toList()
        override fun toString() = "$filternavn med tilgang $tilgang"
    }

    companion object {
        private fun barn(alder: Int, diskresjonskode: String? = null) = BarnUnder18AarData(alder, diskresjonskode)

        private val harBarn = getFiltervalgDefaults().copy(barnUnder18Aar = listOf(BarnUnder18Aar.HAR_BARN_UNDER_18_AAR))
        private val barnMellom1Og5 = getFiltervalgDefaults().copy(barnUnder18AarAlder = listOf("1-5"))

        @JvmStatic
        fun barnefiltre() = listOf(
            Barncase(
                Tilgang.INGEN, "har barn", harBarn,
                BARN_UTEN_KODE, SMABARN_UTEN_KODE, BARN_KODE_7_6_OG_UTEN, BARN_KODE_7_OG_UTEN
            ),
            Barncase(
                Tilgang.KODE_6, "har barn", harBarn,
                BARN_UTEN_KODE, SMABARN_UTEN_KODE, BARN_KODE_6_OG_7, BARN_KODE_7_6_OG_UTEN, BARN_KODE_7_OG_UTEN,
                BARN_KUN_KODE_6, BARN_KODE_19
            ),
            Barncase(
                Tilgang.KODE_7, "har barn", harBarn,
                BARN_UTEN_KODE, SMABARN_UTEN_KODE, BARN_KODE_6_OG_7, BARN_KODE_7_6_OG_UTEN, BARN_KODE_7_OG_UTEN,
                BARN_KUN_KODE_7
            ),
            Barncase(
                Tilgang.KODE_6_OG_7, "har barn", harBarn,
                BARN_UTEN_KODE, SMABARN_UTEN_KODE, BARN_KODE_6_OG_7, BARN_KODE_7_6_OG_UTEN, BARN_KODE_7_OG_UTEN,
                BARN_KUN_KODE_7, BARN_KUN_KODE_6, BARN_KODE_19
            ),
            Barncase(
                Tilgang.INGEN, "barn 1-5 aar", barnMellom1Og5,
                SMABARN_UTEN_KODE
            ),
            Barncase(
                Tilgang.KODE_6, "barn 1-5 aar", barnMellom1Og5,
                SMABARN_UTEN_KODE, BARN_KODE_6_OG_7, BARN_KUN_KODE_6, BARN_KODE_19
            ),
            Barncase(
                Tilgang.KODE_7, "barn 1-5 aar", barnMellom1Og5,
                SMABARN_UTEN_KODE, BARN_KODE_7_6_OG_UTEN, BARN_KODE_7_OG_UTEN, BARN_KUN_KODE_7
            ),
            Barncase(
                Tilgang.KODE_6_OG_7, "barn 1-5 aar", barnMellom1Og5,
                SMABARN_UTEN_KODE, BARN_KODE_6_OG_7, BARN_KODE_7_6_OG_UTEN, BARN_KODE_7_OG_UTEN, BARN_KUN_KODE_7,
                BARN_KUN_KODE_6, BARN_KODE_19
            ),
        )
    }
}
