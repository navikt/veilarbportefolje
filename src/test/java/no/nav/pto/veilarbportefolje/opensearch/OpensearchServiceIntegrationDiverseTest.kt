package no.nav.pto.veilarbportefolje.opensearch

import no.nav.common.types.identer.EnhetId
import no.nav.pto.veilarbportefolje.client.VeilarbVeilederClient
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetAvansertFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.opensearch.domene.OpensearchBrukereMedAntall
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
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
        val underOppfolging = bruker()
        val ikkeUnderOppfolging = bruker { oppfolging = false }
        skrivTilIndeksOgRefresh(listOf(underOppfolging, ikkeUnderOppfolging))

        assertTreff(sok(), underOppfolging)
    }

    @Test
    fun `skal kun hente brukere paa enheten og veilederen det sokes paa`() {
        val brukerPaEnheten = bruker { veileder_id = veilederPaEnhet }
        val brukerPaAnnenEnhet = bruker {
            enhet_id = randomNavKontor().value
            veileder_id = randomVeilederId().value
        }
        skrivTilIndeksOgRefresh(listOf(brukerPaEnheten, brukerPaAnnenEnhet))

        assertTreff(sok(veileder = veilederPaEnhet), brukerPaEnheten)
    }

    @Test
    fun `skal hente ut brukere ved sok paa flere veiledere`() {
        val now = Instant.now().toString()
        val brukerVeileder0 = bruker { veileder_id = veilederPaEnhet; nyesteutlopteaktivitet = now }
        val brukerVeileder1 = bruker { veileder_id = veilederUtenforEnhet; nyesteutlopteaktivitet = now }
        val brukerUtenVeileder = bruker { nyesteutlopteaktivitet = now }
        skrivTilIndeksOgRefresh(listOf(brukerVeileder0, brukerVeileder1, brukerUtenVeileder))

        val filtervalg = getFiltervalgDefaults().copy(
            ferdigfilterListe = listOf(Brukerstatus.UTLOPTE_AKTIVITETER),
            veiledere = listOf(veilederPaEnhet, veilederUtenforEnhet)
        )

        assertTreff(sok(filtervalg), brukerVeileder0, brukerVeileder1)
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = ["Ola Nordmann", "Nordmann Ola"])
    fun `navnesok skal kun matche brukere med baade fornavn og etternavn`(query: String) {
        val olaNordmann = bruker { navn("Ola", "Nordmann") }
        val olaOlsen = bruker { navn("Ola", "Olsen") }
        val kariNordmann = bruker { navn("Kari", "Nordmann") }
        val perAbel = bruker { navn("Per", "Abel") }
        skrivTilIndeksOgRefresh(listOf(olaNordmann, olaOlsen, kariNordmann, perAbel))

        assertTreff(sok(getFiltervalgDefaults().copy(navnEllerFnrQuery = query)), olaNordmann)
    }

    @Test
    fun `brukere uten veileder eller med veileder utenfor enheten er ufordelte`() {
        val utenVeileder = bruker()
        val medVeilederPaEnhet = bruker { veileder_id = veilederPaEnhet }
        val medVeilederUtenforEnhet = bruker { veileder_id = veilederUtenforEnhet }
        skrivTilIndeksOgRefresh(listOf(utenVeileder, medVeilederPaEnhet, medVeilederUtenforEnhet))

        val ufordelte = getFiltervalgDefaults().copy(ferdigfilterListe = listOf(Brukerstatus.UFORDELTE_BRUKERE))

        assertTreff(sok(ufordelte), utenVeileder, medVeilederUtenforEnhet)
        assertTreff(sok(ufordelte, veileder = veilederUtenforEnhet), medVeilederUtenforEnhet)
        assertThat(opensearchService.hentStatusTallForEnhetPortefolje(enhet).ufordelteBrukere).isEqualTo(2)
    }

    @Test
    fun `frontendmodell skal markere bruker med veileder utenfor enheten som ny for enhet`() {
        val fordelt = bruker { veileder_id = veilederPaEnhet }
        val ufordelt = bruker { veileder_id = veilederUtenforEnhet }
        skrivTilIndeksOgRefresh(listOf(fordelt, ufordelt))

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
            List(antall.toInt()) { bruker { veileder_id = veileder } }
        } + bruker()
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
            bruker {
                veileder_id = veilederPaEnhet
                aktiviteter = aktivitetsbruker.aktiviteter
                tiltak = aktivitetsbruker.tiltak
            }
        }
        skrivTilIndeksOgRefresh(brukere.values.toList())

        val filtervalg = getFiltervalgDefaults().copy(aktiviteter = mapOf(aktivitet to verdi))

        assertTreff(sok(filtervalg), *forventet.map(brukere::getValue).toTypedArray())
    }

    enum class Aktivitetsbruker(val aktiviteter: Set<String> = emptySet(), val tiltak: Set<String> = emptySet()) {
        MED_SOKEAVTALE(aktiviteter = setOf("sokeavtale")),
        MED_TILTAK(aktiviteter = setOf("tiltak"), tiltak = setOf("VASV")),
        MED_BEHANDLING(aktiviteter = setOf("behandling")),
        UTEN_AKTIVITETER,
    }

    private fun bruker(oppsett: PortefoljebrukerOpensearchModell.() -> Unit = {}) =
        PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().get(),
            oppfolging = true,
            enhet_id = enhet,
        ).apply(oppsett)

    private fun PortefoljebrukerOpensearchModell.navn(fornavn: String, etternavn: String) {
        this.fornavn = fornavn
        this.etternavn = etternavn
        fullt_navn = "$etternavn, $fornavn"
    }

    private fun sok(filtervalg: Filtervalg = getFiltervalgDefaults(), veileder: String? = null) =
        opensearchService.hentUsensurerteBrukereFraIndeks(
            enhet,
            Optional.ofNullable(veileder),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filtervalg,
            null,
            null
        )

    private fun assertTreff(respons: OpensearchBrukereMedAntall, vararg forventet: PortefoljebrukerOpensearchModell) {
        assertThat(respons.antall).isEqualTo(forventet.size)
        assertThat(respons.brukere.map { it.fnr }).containsExactlyInAnyOrderElementsOf(forventet.map { it.fnr })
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
