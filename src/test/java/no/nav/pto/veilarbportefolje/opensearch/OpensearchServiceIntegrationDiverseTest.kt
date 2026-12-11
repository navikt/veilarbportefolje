package no.nav.pto.veilarbportefolje.opensearch

import no.nav.common.types.identer.EnhetId
import no.nav.pto.veilarbportefolje.client.VeilarbVeilederClient
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetAvansertFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import java.time.Instant
import java.util.*

class OpensearchServiceIntegrationDiverseTest @Autowired constructor(
    private val opensearchService: OpensearchService,
    private val veilarbVeilederClient: VeilarbVeilederClient,
) : EndToEndTest() {

    private lateinit var enhet: String
    private lateinit var veilederPaEnhet: String
    private lateinit var veilederUtenforEnhet: String

    @BeforeEach
    fun setup() {
        enhet = randomNavKontor().value
        veilederPaEnhet = randomVeilederId().value!!
        veilederUtenforEnhet = randomVeilederId().value!!

        Mockito.doReturn(listOf(veilederPaEnhet)).`when`(veilarbVeilederClient).hentVeilederePaaEnhet(EnhetId.of(enhet))
    }

    @AfterEach
    fun cleanup() {
        Mockito.reset(veilarbVeilederClient)
    }

    @Test
    fun `skal kun hente ut brukere under oppfolging`() {
        val underOppfolging = lagBruker(enhet)
        val ikkeUnderOppfolging = lagBruker(enhet) { oppfolging = false }
        skrivTilIndeksOgRefresh(underOppfolging, ikkeUnderOppfolging)

        assertTreff(opensearchService.hentTreffForFiltervalg(enhet), underOppfolging)
    }

    @Test
    fun `skal kun hente brukere paa enheten og veilederen det sokes paa`() {
        val brukerPaEnheten = lagBruker(enhet, veilederPaEnhet)
        val brukerPaAnnenEnhet = lagBruker(enhet) {
            enhet_id = randomNavKontor().value
            veileder_id = randomVeilederId().value
        }
        skrivTilIndeksOgRefresh(brukerPaEnheten, brukerPaAnnenEnhet)

        assertTreff(opensearchService.hentTreffForFiltervalg(enhet, veileder = veilederPaEnhet), brukerPaEnheten)
    }

    @Test
    fun `skal hente ut brukere ved sok paa flere veiledere`() {
        val now = Instant.now().toString()
        val brukerVeileder0 = lagBruker(enhet, veilederPaEnhet) { nyesteutlopteaktivitet = now }
        val brukerVeileder1 = lagBruker(enhet, veilederUtenforEnhet) { nyesteutlopteaktivitet = now }
        val brukerUtenVeileder = lagBruker(enhet) { nyesteutlopteaktivitet = now }
        skrivTilIndeksOgRefresh(brukerVeileder0, brukerVeileder1, brukerUtenVeileder)

        val filtervalg = getFiltervalgDefaults().copy(
            ferdigfilterListe = listOf(Brukerstatus.UTLOPTE_AKTIVITETER),
            veiledere = listOf(veilederPaEnhet, veilederUtenforEnhet)
        )

        assertTreff(opensearchService.hentTreffForFiltervalg(enhet, filtervalg), brukerVeileder0, brukerVeileder1)
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = ["Ola Nordmann", "Nordmann Ola"])
    fun `navnesok skal kun matche brukere med baade fornavn og etternavn`(query: String) {
        val olaNordmann = lagBruker(enhet) { navn("Ola", "Nordmann") }
        val olaOlsen = lagBruker(enhet) { navn("Ola", "Olsen") }
        val kariNordmann = lagBruker(enhet) { navn("Kari", "Nordmann") }
        val perAbel = lagBruker(enhet) { navn("Per", "Abel") }
        skrivTilIndeksOgRefresh(olaNordmann, olaOlsen, kariNordmann, perAbel)

        val filtervalg = getFiltervalgDefaults().copy(navnEllerFnrQuery = query)
        assertTreff(opensearchService.hentTreffForFiltervalg(enhet, filtervalg), olaNordmann)
    }

    @Test
    fun `brukere uten veileder eller med veileder utenfor enheten er ufordelte`() {
        val utenVeileder = lagBruker(enhet)
        val medVeilederPaEnhet = lagBruker(enhet, veilederPaEnhet)
        val medVeilederUtenforEnhet = lagBruker(enhet, veilederUtenforEnhet)
        skrivTilIndeksOgRefresh(utenVeileder, medVeilederPaEnhet, medVeilederUtenforEnhet)

        val ufordelte = getFiltervalgDefaults().copy(ferdigfilterListe = listOf(Brukerstatus.UFORDELTE_BRUKERE))

        assertTreff(opensearchService.hentTreffForFiltervalg(enhet, ufordelte), utenVeileder, medVeilederUtenforEnhet)
        assertTreff(
            opensearchService.hentTreffForFiltervalg(enhet, ufordelte, veilederUtenforEnhet),
            medVeilederUtenforEnhet
        )
        assertThat(opensearchService.hentStatusTallForEnhetPortefolje(enhet).ufordelteBrukere).isEqualTo(2)
    }

    @Test
    fun `frontendmodell skal markere bruker med veileder utenfor enheten som ny for enhet`() {
        val fordelt = lagBruker(enhet, veilederPaEnhet)
        val ufordelt = lagBruker(enhet, veilederUtenforEnhet)
        skrivTilIndeksOgRefresh(fordelt, ufordelt)

        val response = opensearchService.hentBrukere(
            enhet,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults(),
            null,
            null
        )

        val nyForEnhetPerVeileder = response.brukere.associate { it.veilederId to it.etiketter.nyForEnhet }
        assertThat(nyForEnhetPerVeileder).containsExactlyInAnyOrderEntriesOf(
            mapOf(veilederPaEnhet to false, veilederUtenforEnhet to true)
        )
    }

    @Test
    fun `skal hente riktig antall brukere per veileder`() {
        val antallPerVeileder = mapOf("Z000000" to 4L, "Z000001" to 3L, "Z000003" to 2L)
        val brukere = antallPerVeileder.flatMap { (veileder, antall) ->
            List(antall.toInt()) { lagBruker(enhet, veileder) }
        } + lagBruker(enhet)
        skrivTilIndeksOgRefresh(brukere)

        val portefoljestorrelser = opensearchService.hentPortefoljestorrelser(enhet)
            .facetResults.associate { it.value to it.count }

        assertThat(portefoljestorrelser).containsAllEntriesOf(antallPerVeileder)
    }

    @ParameterizedTest(name = "{0} = {1}")
    @MethodSource("aktivitetsfiltre")
    fun `aktivitetsfilter skal returnere brukere med og uten aktivitet`(
        aktivitet: AktivitetFilterverdier,
        verdi: AktivitetAvansertFilterverdier,
        forventet: List<Aktivitetsbruker>,
    ) {
        val brukere = Aktivitetsbruker.entries.associateWith { aktivitetsbruker ->
            lagBruker(enhet) {
                veileder_id = veilederPaEnhet
                aktiviteter = aktivitetsbruker.aktiviteter
                tiltak = aktivitetsbruker.tiltak
            }
        }
        skrivTilIndeksOgRefresh(brukere.values.toList())

        val filtervalg = getFiltervalgDefaults().copy(aktiviteter = mapOf(aktivitet to verdi))

        assertTreff(opensearchService.hentTreffForFiltervalg(enhet, filtervalg), forventet.map(brukere::getValue))
    }

    enum class Aktivitetsbruker(val aktiviteter: Set<String> = emptySet(), val tiltak: Set<String> = emptySet()) {
        MED_SOKEAVTALE(aktiviteter = setOf("sokeavtale")),
        MED_TILTAK(aktiviteter = setOf("tiltak"), tiltak = setOf("VASV")),
        MED_BEHANDLING(aktiviteter = setOf("behandling")),
        UTEN_AKTIVITETER,
    }

    private fun PortefoljebrukerOpensearchModell.navn(fornavn: String, etternavn: String) {
        this.fornavn = fornavn
        this.etternavn = etternavn
        fullt_navn = "$etternavn, $fornavn"
    }

    companion object {
        @JvmStatic
        fun aktivitetsfiltre(): List<Arguments> = with(Aktivitetsbruker.entries) {
            listOf(
                Arguments.of(
                    AktivitetFilterverdier.SOKEAVTALE,
                    AktivitetAvansertFilterverdier.JA,
                    listOf(Aktivitetsbruker.MED_SOKEAVTALE)
                ),
                Arguments.of(
                    AktivitetFilterverdier.SOKEAVTALE,
                    AktivitetAvansertFilterverdier.NEI,
                    minus(Aktivitetsbruker.MED_SOKEAVTALE)
                ),
                Arguments.of(
                    AktivitetFilterverdier.TILTAK,
                    AktivitetAvansertFilterverdier.JA,
                    listOf(Aktivitetsbruker.MED_TILTAK)
                ),
                Arguments.of(
                    AktivitetFilterverdier.TILTAK,
                    AktivitetAvansertFilterverdier.NEI,
                    minus(Aktivitetsbruker.MED_TILTAK)
                ),
            )
        }
    }
}
