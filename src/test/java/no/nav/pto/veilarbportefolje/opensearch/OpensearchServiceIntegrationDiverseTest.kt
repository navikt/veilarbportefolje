package no.nav.pto.veilarbportefolje.opensearch

import no.nav.common.types.identer.EnhetId
import no.nav.pto.veilarbportefolje.client.VeilarbVeilederClient
import no.nav.pto.veilarbportefolje.domene.*
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetAvansertFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.frontendmodell.PortefoljebrukerFrontendModell
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.OpensearchTestClient
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import java.time.*
import java.util.*
import java.util.stream.Collectors
import java.util.stream.Stream

class OpensearchServiceIntegrationDiverseTest @Autowired constructor(
    private val opensearchService: OpensearchService

) : EndToEndTest() {
    @Autowired
    private lateinit var veilarbVeilederClient: VeilarbVeilederClient
    private lateinit var veilederePaEnhet: List<String>
    private lateinit var TEST_ENHET: String
    private lateinit var TEST_VEILEDER_0: String
    private lateinit var TEST_VEILEDER_1: String

    @BeforeEach
    fun setup() {
        TEST_ENHET = randomNavKontor().value
        TEST_VEILEDER_0 = randomVeilederId().value!!
        TEST_VEILEDER_1 = randomVeilederId().value!!

        veilederePaEnhet = listOf(TEST_VEILEDER_0)

        Mockito.doReturn(veilederePaEnhet).`when`(veilarbVeilederClient)
            .hentVeilederePaaEnhet(EnhetId.of(TEST_ENHET))
    }

    @AfterEach
    fun cleanup() {
        Mockito.reset(veilarbVeilederClient)
    }

    @Test
    fun skal_kun_hente_ut_brukere_under_oppfolging() {
        val brukere = listOf(
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().toString(),
                fnr = randomFnr().get(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
            ),
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().toString(),
                fnr = randomFnr().get(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
            ),  // Markert som slettet
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().toString(),
                fnr = randomFnr().get(),
                oppfolging = false,
                enhet_id = TEST_ENHET,
            )
        )

        skrivBrukereTilTestindeks(brukere)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        val brukereMedAntall = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults(),
            null,
            null
        )

        Assertions.assertThat(brukereMedAntall.antall).isEqualTo(2)
    }

    @Test
    fun skal_sette_brukere_med_veileder_fra_annen_enhet_til_ufordelt() {
        val brukere = listOf(
            PortefoljebrukerOpensearchModell(
                fnr = randomFnr().toString(),
                aktoer_id = randomAktorId().toString(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
                aktiviteter = setOf("foo"),
                veileder_id = TEST_VEILEDER_0,
            ),
            PortefoljebrukerOpensearchModell(
                fnr = randomFnr().toString(),
                aktoer_id = randomAktorId().toString(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
                aktiviteter = setOf("foo"),
                veileder_id = TEST_VEILEDER_1,
            )
        )

        skrivBrukereTilTestindeks(brukere)

        val filtervalg = getFiltervalgDefaults().copy(
            ferdigfilterListe = listOf(Brukerstatus.I_AVTALT_AKTIVITET)
        )
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filtervalg,
            null,
            null
        )


        Assertions.assertThat(response.antall).isEqualTo(2)

        val ufordeltBruker: PortefoljebrukerFrontendModell = response.brukere.stream()
            .filter { b: PortefoljebrukerFrontendModell -> TEST_VEILEDER_1 == b.veilederId }
            .toList().first()

        Assertions.assertThat(ufordeltBruker.etiketter.nyForEnhet).isTrue()
    }

    @Test
    fun skal_hente_ut_brukere_ved_soek_paa_flere_veiledere() {
        val now = Instant.now().toString()
        val brukere = listOf(
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().get(),
                fnr = randomFnr().toString(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
                nyesteutlopteaktivitet = now,
                veileder_id = TEST_VEILEDER_0,
            ),
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().get(),
                fnr = randomFnr().toString(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
                nyesteutlopteaktivitet = now,
                veileder_id = TEST_VEILEDER_1,
            ),
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().get(),
                fnr = randomFnr().toString(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
                nyesteutlopteaktivitet = now,
                veileder_id = null,
            )
        )

        skrivBrukereTilTestindeks(brukere)

        val filtervalg = getFiltervalgDefaults().copy(
            ferdigfilterListe = listOf(Brukerstatus.UTLOPTE_AKTIVITETER),
            veiledere = listOf(TEST_VEILEDER_0, TEST_VEILEDER_1)
        )

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filtervalg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(2)
    }

    @Test
    fun skal_ikke_matche_uvedkommende_navn_ved_sok_paa_fornavn_og_etternavn() {
        val treff = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().toString(),
            fnr = randomFnr().get(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            fornavn = "Ola",
            etternavn = "Nordmann",
            fullt_navn = "Nordmann, Ola"
        )

        val kunFornavn = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().toString(),
            fnr = randomFnr().get(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            fornavn = "Ola",
            etternavn = "Olsen",
            fullt_navn = "Olsen, Ola"
        )

        val kunEtternavn = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().toString(),
            fnr = randomFnr().get(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            fornavn = "Kari",
            etternavn = "Nordmann",
            fullt_navn = "Nordmann, Kari"
        )

        val ingenTreff = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().toString(),
            fnr = randomFnr().get(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            fornavn = "Per",
            etternavn = "Abel",
            fullt_navn = "Abel, Per"
        )

        val brukere = listOf(treff, kunFornavn, kunEtternavn, ingenTreff)

        skrivBrukereTilTestindeks(brukere)
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        val filtervalgFornavnEtternavn = getFiltervalgDefaults().copy(
            navnEllerFnrQuery = "Ola Nordmann"
        )
        val responseFornavnEtternavn = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filtervalgFornavnEtternavn,
            null,
            null
        )

        Assertions.assertThat(responseFornavnEtternavn.antall).isEqualTo(1)
        Assertions.assertThat(responseFornavnEtternavn.brukere.map { it.fnr })
            .containsExactly(treff.fnr)

        val filtervalgEtternavnFornavn = getFiltervalgDefaults().copy(
            navnEllerFnrQuery = "Nordmann Ola"
        )
        val responseEtternavnFornavn = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filtervalgEtternavnFornavn,
            null,
            null
        )

        Assertions.assertThat(responseEtternavnFornavn.antall).isEqualTo(1)
        Assertions.assertThat(responseEtternavnFornavn.brukere.map { it.fnr })
            .containsExactly(treff.fnr)
    }

    @Test
    fun skal_hente_riktig_antall_ufordelte_brukere() {
        val brukere = listOf(
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().toString(),
                fnr = randomFnr().get(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
                veileder_id = null,
            ),
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().toString(),
                fnr = randomFnr().get(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
                veileder_id = TEST_VEILEDER_0,
            ),
            PortefoljebrukerOpensearchModell(
                aktoer_id = randomAktorId().toString(),
                fnr = randomFnr().get(),
                oppfolging = true,
                enhet_id = TEST_ENHET,
                veileder_id = LITE_PRIVILEGERT_VEILEDER,
            )
        )

        Mockito.`when`(veilarbVeilederClient.hentVeilederePaaEnhet(ArgumentMatchers.any())).thenReturn(
            listOf(
                TEST_VEILEDER_0
            )
        )

        skrivBrukereTilTestindeks(brukere)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        val filtervalg = getFiltervalgDefaults().copy(
            ferdigfilterListe = listOf(Brukerstatus.UFORDELTE_BRUKERE)
        )
        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filtervalg,
            null,
            null
        )
        Assertions.assertThat(response.antall).isEqualTo(2)
    }

    @Test
    fun skal_hente_riktige_antall_brukere_per_veileder() {
        val veilederId1 = "Z000000"
        val veilederId2 = "Z000001"
        val veilederId3 = "Z000003"

        val brukere = Stream.of(
            veilederId1,
            veilederId1,
            veilederId1,
            veilederId1,
            veilederId2,
            veilederId2,
            veilederId2,
            veilederId3,
            veilederId3,
            null
        )
            .map { id: String? ->
                PortefoljebrukerOpensearchModell(
                    aktoer_id = randomAktorId().get(),
                    fnr = randomFnr().toString(),
                    veileder_id = id,
                    oppfolging = true,
                    enhet_id = TEST_ENHET,
                )
            }
            .collect(Collectors.toList())

        skrivBrukereTilTestindeks(brukere)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        val portefoljestorrelser = opensearchService.hentPortefoljestorrelser(TEST_ENHET)

        Assertions.assertThat(facetResultCountForVeileder(veilederId1, portefoljestorrelser)).isEqualTo(4L)
        Assertions.assertThat(facetResultCountForVeileder(veilederId2, portefoljestorrelser)).isEqualTo(3L)
        Assertions.assertThat(facetResultCountForVeileder(veilederId3, portefoljestorrelser)).isEqualTo(2L)
    }


    @Test
    fun skal_ikke_kunne_hente_brukere_veileder_ikke_har_tilgang_til() {
        val brukerVeilederHarTilgangTil = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
        )

        val brukerVeilederIkkeHarTilgangTil = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = "NEGA_\$testEnhet",
            veileder_id = "NEGA_\$testVeileder",
        )

        val liste = listOf(brukerVeilederHarTilgangTil, brukerVeilederIkkeHarTilgangTil)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults(),
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(userExistsInResponse(brukerVeilederHarTilgangTil, response)).isTrue()
        Assertions.assertThat(userExistsInResponse(brukerVeilederIkkeHarTilgangTil, response)).isFalse()
    }

    @Test
    fun skal_anse_bruker_som_ufordelt_om_bruker_har_veileder_som_ikke_har_tilgang_til_enhet() {
        Mockito.`when`(veilarbVeilederClient.hentVeilederePaaEnhet(ArgumentMatchers.any())).thenReturn(
            listOf(
                TEST_VEILEDER_0
            )
        )

        val brukerMedUfordeltStatus = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = LITE_PRIVILEGERT_VEILEDER,
        )

        val brukerMedFordeltStatus = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
        )

        val liste = listOf(brukerMedUfordeltStatus, brukerMedFordeltStatus)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }


        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.of(LITE_PRIVILEGERT_VEILEDER),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults().copy(
                ferdigfilterListe = listOf(Brukerstatus.UFORDELTE_BRUKERE)
            ),
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(veilederExistsInResponse(LITE_PRIVILEGERT_VEILEDER, response)).isTrue()

        val statustall = opensearchService.hentStatusTallForEnhetPortefolje(
            TEST_ENHET,
            BrukerinnsynTilgangFilterType.BRUKERE_SOM_VEILEDER_HAR_INNSYNSRETT_PÅ
        )
        Assertions.assertThat(statustall.ufordelteBrukere).isEqualTo(1)
    }

    @Test
    fun skal_hente_ut_brukere_som_har_avtale_om_a_soke_jobber() {
        val brukerMedSokeAvtale = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("sokeavtale"),
        )

        val brukerMedBehandling = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("behandling"),
        )

        val brukerMedUtenAktiviteter = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
        )


        val liste = listOf(brukerMedSokeAvtale, brukerMedUtenAktiviteter, brukerMedBehandling)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            aktiviteter = mapOf(AktivitetFilterverdier.SOKEAVTALE to AktivitetAvansertFilterverdier.JA)
        )

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(userExistsInResponse(brukerMedSokeAvtale, response)).isTrue()
    }

    @Test
    fun skal_hente_ut_alle_brukere_unntatt_de_som_har_avtale_om_a_soke_jobber() {
        val brukerMedSokeAvtale = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("sokeavtale"),
        )

        val brukerMedBehandling = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("behandling"),
        )

        val brukerMedUtenAktiviteter = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().toString(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
        )

        val liste = listOf(brukerMedSokeAvtale, brukerMedUtenAktiviteter, brukerMedBehandling)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            aktiviteter = mapOf(AktivitetFilterverdier.SOKEAVTALE to AktivitetAvansertFilterverdier.NEI)
        )

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(2)
        Assertions.assertThat(userExistsInResponse(brukerMedBehandling, response)).isTrue()
        Assertions.assertThat(userExistsInResponse(brukerMedUtenAktiviteter, response)).isTrue()
        Assertions.assertThat(userExistsInResponse(brukerMedSokeAvtale, response)).isFalse()
    }

    @Test
    fun skal_hente_ut_alle_brukere_med_tiltak() {
        val brukerMedTiltak = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("tiltak"),
        )

        val brukerMedBehandling = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("behandling"),
        )

        val brukerUtenAktiviteter = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
        )

        val liste = listOf(brukerMedTiltak, brukerMedBehandling, brukerUtenAktiviteter)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            aktiviteter = mapOf(AktivitetFilterverdier.TILTAK to AktivitetAvansertFilterverdier.JA)
        )

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(userExistsInResponse(brukerMedTiltak, response)).isTrue()
        Assertions.assertThat(userExistsInResponse(brukerMedBehandling, response)).isFalse()
        Assertions.assertThat(userExistsInResponse(brukerUtenAktiviteter, response)).isFalse()
    }

    @Test
    fun skal_hente_ut_alle_brukere_som_ikke_har_tiltak() {
        val brukerMedTiltak = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().toString(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("tiltak"),
            tiltak = setOf("VASV"),
        )

        val brukerMedBehandling = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().toString(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("behandling"),
        )

        val brukerUtenAktiviteter = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().toString(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
        )

        val liste = listOf(brukerMedTiltak, brukerMedBehandling, brukerUtenAktiviteter)

        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            aktiviteter = mapOf(AktivitetFilterverdier.TILTAK to AktivitetAvansertFilterverdier.NEI)
        )

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(2)
        Assertions.assertThat(userExistsInResponse(brukerMedBehandling, response)).isTrue()
        Assertions.assertThat(userExistsInResponse(brukerUtenAktiviteter, response)).isTrue()
        Assertions.assertThat(userExistsInResponse(brukerMedTiltak, response)).isFalse()
    }




    private fun veilederExistsInResponse(veilederId: String, brukere: BrukereMedAntall): Boolean {
        return brukere.brukere.stream()
            .anyMatch { bruker: PortefoljebrukerFrontendModell -> veilederId == bruker.veilederId }
    }

    private fun userExistsInResponse(bruker: PortefoljebrukerOpensearchModell, brukere: BrukereMedAntall): Boolean {
        return brukere.brukere.stream().anyMatch { b: PortefoljebrukerFrontendModell -> bruker.fnr == b.fnr }
    }

    private fun facetResultCountForVeileder(testVeileder1: String, portefoljestorrelser: FacetResults): Long {
        return portefoljestorrelser.facetResults.stream().filter { it: Facet -> testVeileder1 == it.value }
            .map { obj: Facet -> obj.count }.toList().first()
    }

    private fun skrivBrukereTilTestindeks(brukere: List<PortefoljebrukerOpensearchModell>) {
        opensearchIndexer.skrivBulkTilIndeks(BRUKERINDEKS_ALIAS, listOf(*brukere.toTypedArray()))
    }

    companion object {
        private val LITE_PRIVILEGERT_VEILEDER: String = randomVeilederId().value!!
    }
}
