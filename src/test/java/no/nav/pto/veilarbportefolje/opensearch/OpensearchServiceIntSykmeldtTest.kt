package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.domene.filtervalg.Sykmeldt
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SykmeldtForOpensearch
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDate

class OpensearchServiceIntSykmeldtTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    private lateinit var enhet: String
    private lateinit var veileder: String

    @BeforeEach
    fun setup() {
        enhet = randomNavKontor().value
        veileder = randomVeilederId().value!!
    }

    @Test
    fun skal_hente_ut_brukere_som_er_sykmeldt_med_og_uten_arbeidsgiver() {
        val medArbeidsgiver = lagSykmeldtBruker(harArbeidsgiver = true)
        val utenArbeidsgiver = lagSykmeldtBruker(harArbeidsgiver = false)
        val ikkeSykmeldt = lagBruker(enhet, veileder)
        skrivTilIndeksOgRefresh(medArbeidsgiver, utenArbeidsgiver, ikkeSykmeldt)

        assertTreff(hentSykmeldte(Sykmeldt.ER_SYKMELDT_MED_ARBEIDSGIVER), medArbeidsgiver)
        assertTreff(hentSykmeldte(Sykmeldt.ER_SYKMELDT_UTEN_ARBEIDSGIVER), utenArbeidsgiver)
        assertTreff(
            hentSykmeldte(Sykmeldt.ER_SYKMELDT_MED_ARBEIDSGIVER, Sykmeldt.ER_SYKMELDT_UTEN_ARBEIDSGIVER),
            medArbeidsgiver,
            utenArbeidsgiver
        )
    }

    @Test
    fun skal_hente_ut_brukere_som_ikke_er_sykmeldt() {
        val medArbeidsgiver = lagSykmeldtBruker(harArbeidsgiver = true)
        val utenArbeidsgiver = lagSykmeldtBruker(harArbeidsgiver = false)
        val ikkeSykmeldt = lagBruker(enhet, veileder)
        skrivTilIndeksOgRefresh(medArbeidsgiver, utenArbeidsgiver, ikkeSykmeldt)

        assertTreff(hentSykmeldte(Sykmeldt.IKKE_SYKMELDT), ikkeSykmeldt)
        assertTreff(
            hentSykmeldte(Sykmeldt.IKKE_SYKMELDT, Sykmeldt.ER_SYKMELDT_MED_ARBEIDSGIVER),
            ikkeSykmeldt,
            medArbeidsgiver
        )
        assertTreff(hentSykmeldte(*Sykmeldt.entries.toTypedArray()), medArbeidsgiver, utenArbeidsgiver, ikkeSykmeldt)
    }

    private fun lagSykmeldtBruker(harArbeidsgiver: Boolean) = lagBruker(enhet, veileder) {
        sykmeldt = SykmeldtForOpensearch(
            startdato = LocalDate.now().minusWeeks(2),
            sluttdato = LocalDate.now().plusWeeks(2),
            harArbeidsgiver = harArbeidsgiver
        )
    }

    private fun hentSykmeldte(vararg filter: Sykmeldt) =
        opensearchService.hentTreffForFiltervalg(enhet, getFiltervalgDefaults().copy(sykmeldt = filter.toList()), veileder)
}
