package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.gjeldende14aVedtak.GjeldendeVedtak14a
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.vedtakstotte.Hovedmal
import no.nav.pto.veilarbportefolje.vedtakstotte.Innsatsgruppe
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.beans.factory.annotation.Autowired
import java.time.ZoneOffset
import java.time.ZonedDateTime

class OpensearchServiceInt14aVedtakTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    @ParameterizedTest(name = "{0}")
    @MethodSource("vedtak14aFiltre")
    fun `14a-filter skal kun returnere brukere med riktig utkast eller vedtak`(case: Vedtak14aCase) {
        val enhet = randomNavKontor().value
        val brukere = Testbruker.entries.associateWith { lagBruker(enhet, oppsett = it.oppsett) }
        skrivTilIndeksOgRefresh(brukere.values.toList())

        assertTreff(opensearchService.hentTreffForFiltervalg(enhet, case.filtervalg), case.forventet.map(brukere::getValue))
    }

    enum class Testbruker(val oppsett: PortefoljebrukerOpensearchModell.() -> Unit) {
        UTKAST({ utkast(status = "Utkast") }),
        UTKAST_VENTER_PA_TILBAKEMELDING({ utkast(status = "Venter på tilbakemelding") }),
        VARIG_OKE_DELTAKELSE({
            gjeldendeVedtak14a = vedtak(Innsatsgruppe.VARIG_TILPASSET_INNSATS, Hovedmal.OKE_DELTAKELSE)
        }),
        GRADERT_SKAFFE_ARBEID({
            gjeldendeVedtak14a = vedtak(Innsatsgruppe.GRADERT_VARIG_TILPASSET_INNSATS, Hovedmal.SKAFFE_ARBEID)
        }),
        STANDARD_BEHOLDE_ARBEID({
            gjeldendeVedtak14a = vedtak(Innsatsgruppe.STANDARD_INNSATS, Hovedmal.BEHOLDE_ARBEID)
        }),
        UTEN_UTKAST_OG_VEDTAK({}),
    }

    class Vedtak14aCase(
        private val navn: String,
        val filtervalg: Filtervalg,
        vararg forventet: Testbruker,
    ) {
        val forventet = forventet.toList()
        override fun toString() = navn
    }

    companion object {
        private fun PortefoljebrukerOpensearchModell.utkast(status: String) {
            utkast_14a_status = status
            utkast_14a_ansvarlig_veileder = "Z123456"
            utkast_14a_status_endret = "2024-06-01T12:00:00Z"
        }

        private fun vedtak(innsatsgruppe: Innsatsgruppe, hovedmal: Hovedmal) =
            GjeldendeVedtak14a(innsatsgruppe, hovedmal, ZonedDateTime.of(2024, 1, 1, 12, 0, 0, 0, ZoneOffset.UTC))

        @JvmStatic
        fun vedtak14aFiltre() = listOf(
            Vedtak14aCase(
                "Under vurdering (utkast)",
                getFiltervalgDefaults().copy(ferdigfilterListe = listOf(Brukerstatus.UNDER_VURDERING)),
                Testbruker.UTKAST, Testbruker.UTKAST_VENTER_PA_TILBAKEMELDING,
            ),
            Vedtak14aCase(
                "Har gjeldende 14a-vedtak",
                getFiltervalgDefaults().copy(gjeldendeVedtak14a = listOf("HAR_14A_VEDTAK")),
                Testbruker.VARIG_OKE_DELTAKELSE, Testbruker.GRADERT_SKAFFE_ARBEID, Testbruker.STANDARD_BEHOLDE_ARBEID,
            ),
            Vedtak14aCase(
                "Har ikke gjeldende 14a-vedtak",
                getFiltervalgDefaults().copy(gjeldendeVedtak14a = listOf("HAR_IKKE_14A_VEDTAK")),
                Testbruker.UTKAST, Testbruker.UTKAST_VENTER_PA_TILBAKEMELDING, Testbruker.UTEN_UTKAST_OG_VEDTAK,
            ),
            Vedtak14aCase(
                "Har og har ikke gjeldende 14a-vedtak",
                getFiltervalgDefaults().copy(gjeldendeVedtak14a = listOf("HAR_14A_VEDTAK", "HAR_IKKE_14A_VEDTAK")),
                *Testbruker.entries.toTypedArray(),
            ),
            Vedtak14aCase(
                "Innsatsgruppe",
                getFiltervalgDefaults().copy(
                    innsatsgruppeGjeldendeVedtak14a = listOf(
                        Innsatsgruppe.VARIG_TILPASSET_INNSATS,
                        Innsatsgruppe.STANDARD_INNSATS
                    )
                ),
                Testbruker.VARIG_OKE_DELTAKELSE, Testbruker.STANDARD_BEHOLDE_ARBEID,
            ),
            Vedtak14aCase(
                "Hovedmål",
                getFiltervalgDefaults().copy(
                    hovedmalGjeldendeVedtak14a = listOf(
                        Hovedmal.SKAFFE_ARBEID,
                        Hovedmal.OKE_DELTAKELSE
                    )
                ),
                Testbruker.VARIG_OKE_DELTAKELSE, Testbruker.GRADERT_SKAFFE_ARBEID,
            ),
        )
    }
}
