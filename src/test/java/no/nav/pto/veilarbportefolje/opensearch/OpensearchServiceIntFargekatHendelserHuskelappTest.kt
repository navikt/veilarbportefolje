package no.nav.pto.veilarbportefolje.opensearch

import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.domene.BrukereMedAntall
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.domene.frontendmodell.PortefoljebrukerFrontendModell
import no.nav.pto.veilarbportefolje.fargekategori.FargekategoriVerdi
import no.nav.pto.veilarbportefolje.hendelsesfilter.Kategori
import no.nav.pto.veilarbportefolje.hendelsesfilter.genererRandomHendelse
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakshendelse
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakstype
import no.nav.pto.veilarbportefolje.util.BrukerComparator
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.OpensearchTestClient
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.*

class OpensearchServiceIntFargekatHendelserHuskelappTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    private lateinit var TEST_ENHET: String
    private lateinit var TEST_VEILEDER_0: String

    @BeforeEach
    fun setup() {
        TEST_ENHET = randomNavKontor().value
        TEST_VEILEDER_0 = randomVeilederId().value!!
    }

    @Test
    fun test_filtrering_fargekategori() {
        val bruker1 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            fargekategori = FargekategoriVerdi.FARGEKATEGORI_D.name,
            fargekategori_enhetId = TEST_ENHET,
        )


        val bruker2 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            fargekategori = FargekategoriVerdi.FARGEKATEGORI_A.name,
            fargekategori_enhetId = TEST_ENHET,
        )


        val bruker3 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            fargekategori = FargekategoriVerdi.FARGEKATEGORI_A.name,
            fargekategori_enhetId = TEST_ENHET,
        )


        val bruker4 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            fargekategori = FargekategoriVerdi.FARGEKATEGORI_B.name,
            fargekategori_enhetId = TEST_ENHET,
        )


        val bruker5 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
        )


        val bruker6 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
        )


        val liste = listOf(bruker1, bruker2, bruker3, bruker4, bruker5, bruker6)

        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            fargekategorier = listOf(
                FargekategoriVerdi.FARGEKATEGORI_B.name,
                FargekategoriVerdi.FARGEKATEGORI_A.name
            )
        )

        var response: BrukereMedAntall = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(3)
        org.junit.jupiter.api.Assertions.assertTrue(
            response.brukere.stream().map { obj: PortefoljebrukerFrontendModell -> obj.fnr }.toList()
                .containsAll(
                    listOf(bruker2.fnr, bruker3.fnr, bruker4.fnr)
                )
        )

        response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults().copy(
                fargekategorier = listOf("INGEN_KATEGORI")
            ),
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(2)
        org.junit.jupiter.api.Assertions.assertTrue(
            response.brukere.stream().map { obj: PortefoljebrukerFrontendModell -> obj.fnr }.toList()
                .containsAll(
                    listOf(bruker5.fnr, bruker6.fnr)
                )
        )
    }

    @Test
    fun test_filtrering_og_statustall_tiltakshendelser() {
        val bruker1 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            tiltakshendelse = null,
        )

        val bruker2Fnr = Fnr.of("02020222222")
        val bruker2UUID = UUID.randomUUID()
        val bruker2Opprettet = LocalDateTime.now()
        val bruker2Tekst = "Forslag: Endre alt"
        val bruker2Lenke = "http.cat/200"
        val bruker2Tiltakstype = Tiltakstype.ARBFORB

        val bruker2 = PortefoljebrukerOpensearchModell(
            fnr = bruker2Fnr.toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            tiltakshendelse = Tiltakshendelse(
                bruker2UUID,
                bruker2Opprettet,
                bruker2Tekst,
                bruker2Lenke,
                bruker2Tiltakstype,
                bruker2Fnr
            )
        )

        val bruker3Fnr = Fnr.of("03030333333")
        val bruker3UUID = UUID.randomUUID()
        val bruker3Opprettet = LocalDateTime.now()
        val bruker3Tekst = "Forslag: Endre alt"
        val bruker3Lenke = "http.cat/200"
        val bruker3Tiltakstype = Tiltakstype.ARBFORB

        val bruker3 = PortefoljebrukerOpensearchModell(
            fnr = bruker3Fnr.toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            tiltakshendelse = Tiltakshendelse(
                bruker3UUID,
                bruker3Opprettet,
                bruker3Tekst,
                bruker3Lenke,
                bruker3Tiltakstype,
                bruker3Fnr
            ),
        )

        val brukere = listOf(bruker1, bruker2, bruker3)

        skrivBrukereTilTestindeks(brukere)
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults().copy(
                ferdigfilterListe = listOf(Brukerstatus.TILTAKSHENDELSER)
            ),
            null,
            null
        )
        val sorterteBrukere = response.brukere.stream().sorted(BrukerComparator()).toList()

        Assertions.assertThat(response.antall).isEqualTo(2)
        Assertions.assertThat(sorterteBrukere[0].fnr).isEqualTo(bruker2Fnr.toString())
        Assertions.assertThat(sorterteBrukere[1].fnr).isEqualTo(bruker3Fnr.toString())

        val statustall = opensearchService.hentStatustallForVeilederPortefolje(
            TEST_VEILEDER_0,
            TEST_ENHET
        )
        Assertions.assertThat(statustall.tiltakshendelser).isEqualTo(2)
    }

    @Test
    fun test_filtrering_og_statustall_utgatte_varsel() {
        val oppfolgingsBruker1 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            hendelser = emptyMap()
        )

        val oppfolgingsBruker2Fnr = Fnr.of("02020222222")
        val utgattVarselBruker2 = genererRandomHendelse(Kategori.UTGATT_VARSEL).hendelse

        val oppfolgingsBruker2 = PortefoljebrukerOpensearchModell(
            fnr = oppfolgingsBruker2Fnr.toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            hendelser = mapOf(Kategori.UTGATT_VARSEL to utgattVarselBruker2),
        )

        val oppfolgingsBruker3Fnr = Fnr.of("03030333333")
        val utgattVarselBruker3 = genererRandomHendelse(Kategori.UTGATT_VARSEL).hendelse

        val bruker3 = PortefoljebrukerOpensearchModell(
            fnr = oppfolgingsBruker3Fnr.toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            hendelser = mapOf(Kategori.UTGATT_VARSEL to utgattVarselBruker3),
        )

        val brukere = listOf(oppfolgingsBruker1, oppfolgingsBruker2, bruker3)

        skrivBrukereTilTestindeks(brukere)
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = listOf(Brukerstatus.UTGATTE_VARSEL)
        )

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )
        val sorterteBrukere = response.brukere.stream().sorted(BrukerComparator()).toList()

        Assertions.assertThat(response.antall).isEqualTo(2)
        Assertions.assertThat(sorterteBrukere[0].fnr).isEqualTo(oppfolgingsBruker2Fnr.toString())
        Assertions.assertThat(sorterteBrukere[1].fnr).isEqualTo(oppfolgingsBruker3Fnr.toString())

        val statustallForVeiledar = opensearchService.hentStatustallForVeilederPortefolje(
            TEST_VEILEDER_0,
            TEST_ENHET
        )
        Assertions.assertThat(statustallForVeiledar.utgatteVarsel).isEqualTo(2)

        val statustallForEnhet = opensearchService.hentStatusTallForEnhetPortefolje(
            TEST_ENHET,
            BrukerinnsynTilgangFilterType.BRUKERE_SOM_VEILEDER_HAR_INNSYNSRETT_PÅ
        )
        Assertions.assertThat(statustallForEnhet.utgatteVarsel).isEqualTo(2)
    }

    @Test
    fun skal_kunne_filtrere_pa_hendelsefilter_cv_kan_deles_stilling_fra_nav() {
        // Given
        val cvKanDelesBruker1 = genererRandomHendelse(
            kategori = Kategori.SAMTYKKE_TIL_CVDELING,
            hendelseDato = ZonedDateTime.of(2024, 1, 1, 12, 0, 0, 0, ZoneId.systemDefault())
        ).hendelse
        val cvKanDelesBruker2 = genererRandomHendelse(
            kategori = Kategori.SAMTYKKE_TIL_CVDELING,
            hendelseDato = ZonedDateTime.of(2023, 1, 1, 12, 0, 0, 0, ZoneId.systemDefault())
        ).hendelse
        val annenHendelse = genererRandomHendelse(kategori = Kategori.KANDIDAT_FOR_UTMELDING).hendelse

        val bruker1 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = AktorId.of("1111111111111").toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            hendelser = mapOf(Kategori.SAMTYKKE_TIL_CVDELING to cvKanDelesBruker1),
        )

        val bruker2 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = AktorId.of("2222222222222").toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            hendelser = mapOf(Kategori.SAMTYKKE_TIL_CVDELING to cvKanDelesBruker2),
        )

        val bruker3 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = AktorId.of("3333333333333").toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            enhet_id = TEST_ENHET,
            hendelser = mapOf(Kategori.KANDIDAT_FOR_UTMELDING to annenHendelse),
        )

        val brukere = listOf(bruker1, bruker2, bruker3)

        skrivBrukereTilTestindeks(brukere)
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }

        // When
        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = listOf(Brukerstatus.CV_KAN_DELES_STILLING_FRA_NAV)
        )

        val response = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )
        val statustall = opensearchService.hentStatustallForVeilederPortefolje(TEST_VEILEDER_0, TEST_ENHET)

        // Then
        Assertions.assertThat(response.antall).isEqualTo(2)
        Assertions.assertThat(response.brukere.map { it.aktoerid })
            .containsExactlyInAnyOrder(bruker1.aktoer_id, bruker2.aktoer_id)
        Assertions.assertThat(response.brukere.map { it.hendelse?.beskrivelse })
            .containsExactlyInAnyOrder(cvKanDelesBruker1.beskrivelse, cvKanDelesBruker2.beskrivelse)
        Assertions.assertThat(statustall.cvKanDelesStillingFraNav).isEqualTo(2)
    }

    private fun skrivBrukereTilTestindeks(brukere: List<PortefoljebrukerOpensearchModell>) {
        opensearchIndexer.skrivBulkTilIndeks(BRUKERINDEKS_ALIAS, listOf(*brukere.toTypedArray()))
    }
}
