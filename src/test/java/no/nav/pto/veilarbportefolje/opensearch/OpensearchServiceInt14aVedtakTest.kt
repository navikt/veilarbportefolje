package no.nav.pto.veilarbportefolje.opensearch

import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.frontendmodell.PortefoljebrukerFrontendModell
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.gjeldende14aVedtak.GjeldendeVedtak14a
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.siste14aVedtak.Siste14aVedtakForBruker
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.OpensearchTestClient
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import no.nav.pto.veilarbportefolje.vedtakstotte.Hovedmal
import no.nav.pto.veilarbportefolje.vedtakstotte.Innsatsgruppe
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.*

class OpensearchServiceInt14aVedtakTest @Autowired constructor(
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
    fun skal_hente_alle_brukere_som_har_vedtak() {
        val utcDato = "2024-06-01T12:00:00Z"
        val brukerMedVedtak = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            utkast_14a_status = "Utkast",
            utkast_14a_ansvarlig_veileder = "BVeileder",
            utkast_14a_status_endret = utcDato
        )

        val brukerMedVedtak1 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            utkast_14a_status = "Venter på tilbakemelding",
            utkast_14a_ansvarlig_veileder = "CVeileder",
            utkast_14a_status_endret = utcDato
        )

        val brukerMedVedtak2 = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            utkast_14a_status = "Venter på tilbakemelding",
            utkast_14a_ansvarlig_veileder = "AVeileder",
            utkast_14a_status_endret = utcDato
        )

        val brukerUtenVedtak = PortefoljebrukerOpensearchModell(
            fnr = randomFnr().toString(),
            aktoer_id = randomAktorId().toString(),
            oppfolging = true,
            veileder_id = TEST_VEILEDER_0,
            ny_for_veileder = false,
            enhet_id = TEST_ENHET,
            aktiviteter = setOf("egen"),
        )

        val liste = listOf(
            brukerMedVedtak,
            brukerMedVedtak1,
            brukerMedVedtak2,
            brukerUtenVedtak
        )

        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = listOf(Brukerstatus.UNDER_VURDERING)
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

        Assertions.assertThat(response.antall).isEqualTo(3)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }
            .containsExactlyInAnyOrder(
                brukerMedVedtak.fnr,
                brukerMedVedtak1.fnr,
                brukerMedVedtak2.fnr,
            )
    }

    @Test
    fun skal_hente_brukere_med_gjeldendeVedtak14a() {
        val brukerMedSiste14aVedtakFnr = randomFnr()
        val brukerUtenSiste14aVedtakFnr = randomFnr()
        val brukerMedSiste14aVedtakAktorId = randomAktorId()
        val brukerUtenSiste14aVedtakAktorId = randomAktorId()
        val innsatsgruppe = Innsatsgruppe.STANDARD_INNSATS
        val hovedmal = Hovedmal.BEHOLDE_ARBEID
        val fattetDato = ZonedDateTime.now()
        val fraArena = false
        val siste14aVedtakForBruker = Siste14aVedtakForBruker(
            brukerMedSiste14aVedtakAktorId,
            innsatsgruppe,
            hovedmal,
            fattetDato,
            fraArena
        )
        skrivBrukereTilTestindeks(
            listOf(
                PortefoljebrukerOpensearchModell(
                    fnr = brukerMedSiste14aVedtakFnr.get(),
                    aktoer_id = brukerMedSiste14aVedtakAktorId.get(),
                    enhet_id = TEST_ENHET,
                    oppfolging = true,
                    gjeldendeVedtak14a =
                        GjeldendeVedtak14a(
                            siste14aVedtakForBruker.innsatsgruppe,
                            siste14aVedtakForBruker.hovedmal,
                            siste14aVedtakForBruker.fattetDato
                        )
                ),
                PortefoljebrukerOpensearchModell(
                    fnr = brukerUtenSiste14aVedtakFnr.get(),
                    aktoer_id = brukerUtenSiste14aVedtakAktorId.get(),
                    enhet_id = TEST_ENHET,
                    oppfolging = true,
                )
            )
        )
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == 2 }

        val respons = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults().copy(
                gjeldendeVedtak14a = listOf("HAR_14A_VEDTAK")
            ),
            null,
            null
        )
        Assertions.assertThat(respons.antall).isEqualTo(1)
        val brukerFraOpenSearch: PortefoljebrukerFrontendModell = respons.brukere.first()
        Assertions.assertThat(brukerFraOpenSearch.fnr).isEqualTo(brukerMedSiste14aVedtakFnr.get())
        Assertions.assertThat(brukerFraOpenSearch.aktoerid).isEqualTo(brukerMedSiste14aVedtakAktorId.get())
        val brukerFraOpenSearchGjeldendeVedtak14a = brukerFraOpenSearch.vedtak14a.gjeldendeVedtak14a
        Assertions.assertThat(brukerFraOpenSearchGjeldendeVedtak14a).isNotNull()
        Assertions.assertThat(brukerFraOpenSearchGjeldendeVedtak14a?.innsatsgruppe).isEqualTo(innsatsgruppe)
        Assertions.assertThat(brukerFraOpenSearchGjeldendeVedtak14a?.hovedmal).isEqualTo(hovedmal)
    }

    @Test
    fun skal_hente_brukere_uten_gjeldendeVedtak14a() {
        val brukerMedSiste14aVedtakFnr = randomFnr()
        val brukerUtenSiste14aVedtakFnr = randomFnr()
        val brukerMedSiste14aVedtakAktorId = randomAktorId()
        val brukerUtenSiste14aVedtakAktorId = randomAktorId()
        val innsatsgruppe = Innsatsgruppe.STANDARD_INNSATS
        val hovedmal = Hovedmal.BEHOLDE_ARBEID
        val fattetDato = ZonedDateTime.now()
        val fraArena = false
        val siste14aVedtakForBruker = Siste14aVedtakForBruker(
            brukerMedSiste14aVedtakAktorId,
            innsatsgruppe,
            hovedmal,
            fattetDato,
            fraArena
        )
        skrivBrukereTilTestindeks(
            listOf(
                PortefoljebrukerOpensearchModell(
                    fnr = brukerMedSiste14aVedtakFnr.get(),
                    aktoer_id = brukerMedSiste14aVedtakAktorId.get(),
                    enhet_id = TEST_ENHET,
                    oppfolging = true,
                    gjeldendeVedtak14a = GjeldendeVedtak14a(
                        siste14aVedtakForBruker.innsatsgruppe,
                        siste14aVedtakForBruker.hovedmal,
                        siste14aVedtakForBruker.fattetDato
                    ),
                ),
                PortefoljebrukerOpensearchModell(
                    fnr = brukerUtenSiste14aVedtakFnr.get(),
                    aktoer_id = brukerUtenSiste14aVedtakAktorId.get(),
                    enhet_id = TEST_ENHET,
                    oppfolging = true,
                )

            )
        )
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == 2 }

        val respons = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults().copy(
                gjeldendeVedtak14a = listOf("HAR_IKKE_14A_VEDTAK")
            ),
            null,
            null
        )
        Assertions.assertThat(respons.antall).isEqualTo(1)
        val brukerFraOpenSearch: PortefoljebrukerFrontendModell = respons.brukere.first()
        Assertions.assertThat(brukerFraOpenSearch.fnr).isEqualTo(brukerUtenSiste14aVedtakFnr.get())
        Assertions.assertThat(brukerFraOpenSearch.aktoerid)
            .isEqualTo(brukerUtenSiste14aVedtakAktorId.get())
        val brukerFraOpenSearchGjeldendeVedtak14a = brukerFraOpenSearch.vedtak14a.gjeldendeVedtak14a
        Assertions.assertThat(brukerFraOpenSearchGjeldendeVedtak14a).isNull()
    }

    @Test
    fun skal_hente_brukere_med_og_uten_gjeldendeVedtak14a() {
        val brukerMedSiste14aVedtakFnr = randomFnr()
        val brukerUtenSiste14aVedtakFnr = randomFnr()
        val brukerMedSiste14aVedtakAktorId = randomAktorId()
        val brukerUtenSiste14aVedtakAktorId = randomAktorId()
        val innsatsgruppe = Innsatsgruppe.STANDARD_INNSATS
        val hovedmal = Hovedmal.BEHOLDE_ARBEID
        val fattetDato = ZonedDateTime.now()
        val fraArena = false
        val siste14aVedtakForBruker = Siste14aVedtakForBruker(
            brukerMedSiste14aVedtakAktorId,
            innsatsgruppe,
            hovedmal,
            fattetDato,
            fraArena
        )
        skrivBrukereTilTestindeks(
            listOf(
                PortefoljebrukerOpensearchModell(
                    fnr = brukerMedSiste14aVedtakFnr.get(),
                    aktoer_id = brukerMedSiste14aVedtakAktorId.get(),
                    enhet_id = TEST_ENHET,
                    oppfolging = true,
                    gjeldendeVedtak14a = GjeldendeVedtak14a(
                        siste14aVedtakForBruker.innsatsgruppe,
                        siste14aVedtakForBruker.hovedmal,
                        siste14aVedtakForBruker.fattetDato
                    ),
                ),
                PortefoljebrukerOpensearchModell(
                    fnr = brukerUtenSiste14aVedtakFnr.get(),
                    aktoer_id = brukerUtenSiste14aVedtakAktorId.get(),
                    enhet_id = TEST_ENHET,
                    oppfolging = true,
                )
            )
        )
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == 2 }

        val respons = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults().copy(
                gjeldendeVedtak14a = listOf("HAR_14A_VEDTAK", "HAR_IKKE_14A_VEDTAK")
            ),
            null,
            null
        )
        Assertions.assertThat(respons.antall).isEqualTo(2)
    }

    @Test
    fun skal_hente_brukere_med_innsatsgruppeGjeldendeVedtak14a() {
        val brukerMedSiste14aVedtakFnr1 = Fnr.of("11111111111")
        val brukerMedSiste14aVedtakFnr2 = Fnr.of("22222222222")
        val brukerMedSiste14aVedtakFnr3 = Fnr.of("33333333333")
        val brukerUtenSiste14aVedtakFnr = Fnr.of("44444444444")

        val bruker1 = PortefoljebrukerOpensearchModell(
            fnr = brukerMedSiste14aVedtakFnr1.get(),
            aktoer_id = randomAktorId().get(),
            enhet_id = TEST_ENHET,
            oppfolging = true,
            gjeldendeVedtak14a = GjeldendeVedtak14a(
                Innsatsgruppe.VARIG_TILPASSET_INNSATS,
                Hovedmal.OKE_DELTAKELSE,
                ZonedDateTime.of(2024, 1, 1, 12, 0, 0, 0, ZoneId.systemDefault())
            ),
        )

        val bruker2 = PortefoljebrukerOpensearchModell(
            fnr = brukerMedSiste14aVedtakFnr2.get(),
            aktoer_id = randomAktorId().get(),
            enhet_id = TEST_ENHET,
            oppfolging = true,
            gjeldendeVedtak14a = GjeldendeVedtak14a(
                Innsatsgruppe.GRADERT_VARIG_TILPASSET_INNSATS,
                Hovedmal.SKAFFE_ARBEID,
                ZonedDateTime.of(2022, 1, 1, 12, 0, 0, 0, ZoneId.systemDefault())
            ),
        )

        val bruker3 = PortefoljebrukerOpensearchModell(
            fnr = brukerMedSiste14aVedtakFnr3.get(),
            aktoer_id = randomAktorId().get(),
            enhet_id = TEST_ENHET,
            oppfolging = true,
            gjeldendeVedtak14a = GjeldendeVedtak14a(
                Innsatsgruppe.STANDARD_INNSATS,
                Hovedmal.BEHOLDE_ARBEID,
                ZonedDateTime.of(2020, 1, 1, 12, 0, 0, 0, ZoneId.systemDefault())
            ),
        )

        val brukerUtenGjeldendeVedtak = PortefoljebrukerOpensearchModell(
            fnr = brukerUtenSiste14aVedtakFnr.get(),
            aktoer_id = randomAktorId().get(),
            enhet_id = TEST_ENHET,
            oppfolging = true,
        )

        val liste = listOf(bruker1, bruker2, bruker3, brukerUtenGjeldendeVedtak)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filtervalg = getFiltervalgDefaults().copy(
            innsatsgruppeGjeldendeVedtak14a =
                listOf(
                    Innsatsgruppe.VARIG_TILPASSET_INNSATS,
                    Innsatsgruppe.STANDARD_INNSATS
                )
        )

        val respons = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            filtervalg,
            null,
            null
        )

        Assertions.assertThat(respons.antall).isEqualTo(2)
        Assertions.assertThat(respons.brukere).extracting<String> { it.fnr }
            .containsExactlyInAnyOrder(brukerMedSiste14aVedtakFnr1.get(), brukerMedSiste14aVedtakFnr3.get())
    }

    @Test
    fun skal_hente_brukere_med_hovedmalGjeldendeVedtak14a() {
        val brukerMedSiste14aVedtakFnr1 = Fnr.of("11111111111")
        val brukerMedSiste14aVedtakFnr2 = Fnr.of("22222222222")
        val brukerMedSiste14aVedtakFnr3 = Fnr.of("33333333333")
        val brukerUtenSiste14aVedtakFnr = Fnr.of("44444444444")

        val bruker1 = PortefoljebrukerOpensearchModell(
            fnr = brukerMedSiste14aVedtakFnr1.get(),
            aktoer_id = randomAktorId().get(),
            enhet_id = TEST_ENHET,
            oppfolging = true,
            gjeldendeVedtak14a = GjeldendeVedtak14a(
                Innsatsgruppe.GRADERT_VARIG_TILPASSET_INNSATS,
                Hovedmal.OKE_DELTAKELSE,
                ZonedDateTime.of(
                    2024,
                    1,
                    1,
                    12,
                    0,
                    0,
                    0,
                    ZoneId.systemDefault()
                )
            ),
        )

        val bruker2 = PortefoljebrukerOpensearchModell(
            fnr = brukerMedSiste14aVedtakFnr2.get(),
            aktoer_id = randomAktorId().get(),
            enhet_id = TEST_ENHET,
            oppfolging = true,
            gjeldendeVedtak14a = GjeldendeVedtak14a(
                Innsatsgruppe.GRADERT_VARIG_TILPASSET_INNSATS,
                Hovedmal.SKAFFE_ARBEID,
                ZonedDateTime.of(
                    2022,
                    1,
                    1,
                    12,
                    0,
                    0,
                    0,
                    ZoneId.systemDefault()
                )
            ),
        )

        val bruker3 = PortefoljebrukerOpensearchModell(
            fnr = brukerMedSiste14aVedtakFnr3.get(),
            aktoer_id = randomAktorId().get(),
            enhet_id = TEST_ENHET,
            oppfolging = true,
            gjeldendeVedtak14a = GjeldendeVedtak14a(
                Innsatsgruppe.STANDARD_INNSATS,
                Hovedmal.BEHOLDE_ARBEID,
                ZonedDateTime.of(
                    2020,
                    1,
                    1,
                    12,
                    0,
                    0,
                    0,
                    ZoneId.systemDefault()
                )
            )
        )

        val brukerUtenGjeldendeVedtak = PortefoljebrukerOpensearchModell(
            fnr = brukerUtenSiste14aVedtakFnr.get(),
            aktoer_id = randomAktorId().get(),
            enhet_id = TEST_ENHET,
            oppfolging = true,
        )

        val liste = listOf(bruker1, bruker2, bruker3, brukerUtenGjeldendeVedtak)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filtervalg = getFiltervalgDefaults().copy(
            hovedmalGjeldendeVedtak14a =
                listOf(
                    Hovedmal.SKAFFE_ARBEID,
                    Hovedmal.OKE_DELTAKELSE
                )
        )

        val respons = opensearchService.hentBrukere(
            TEST_ENHET,
            Optional.empty(),
            Sorteringsrekkefolge.STIGENDE,
            Sorteringsfelt.IKKE_SATT,
            filtervalg,
            null,
            null
        )

        Assertions.assertThat(respons.antall).isEqualTo(2)
        Assertions.assertThat(respons.brukere).extracting<String> { it.fnr }
            .containsExactlyInAnyOrder(brukerMedSiste14aVedtakFnr1.get(), brukerMedSiste14aVedtakFnr2.get())
    }

    private fun skrivBrukereTilTestindeks(brukere: List<PortefoljebrukerOpensearchModell>) {
        opensearchIndexer.skrivBulkTilIndeks(
            BRUKERINDEKS_ALIAS,
            listOf(*brukere.toTypedArray())
        )
    }
}
