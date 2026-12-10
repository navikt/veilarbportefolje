package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.filtervalg.Sykmeldt
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SykmeldtForOpensearch
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.OpensearchTestClient
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDate
import java.util.*

class OpensearchServiceIntSykmeldtTest @Autowired constructor(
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
    fun skal_hente_ut_brukere_som_er_sykmeldt_med_og_uten_arbeidsgiver() {
        val medArbeidsgiver = lagSykmeldtBruker(harArbeidsgiver = true)
        val utenArbeidsgiver = lagSykmeldtBruker(harArbeidsgiver = false)
        val ikkeSykmeldt = lagSykmeldtBruker().copy(sykmeldt = null)
        skrivOgVent(listOf(medArbeidsgiver, utenArbeidsgiver, ikkeSykmeldt))

        val kunMedArbeidsgiver = hentSykmeldte(filter = listOf(Sykmeldt.ER_SYKMELDT_MED_ARBEIDSGIVER))
        val kunUtenArbeidsgiver = hentSykmeldte(filter = listOf(Sykmeldt.ER_SYKMELDT_UTEN_ARBEIDSGIVER))
        val begge = hentSykmeldte(
            filter = listOf(Sykmeldt.ER_SYKMELDT_MED_ARBEIDSGIVER, Sykmeldt.ER_SYKMELDT_UTEN_ARBEIDSGIVER)
        )

        assertThat(kunMedArbeidsgiver).containsExactly(medArbeidsgiver.fnr)
        assertThat(kunUtenArbeidsgiver).containsExactly(utenArbeidsgiver.fnr)
        assertThat(begge).containsExactlyInAnyOrder(medArbeidsgiver.fnr, utenArbeidsgiver.fnr)
    }

    @Test
    fun skal_hente_ut_brukere_som_ikke_er_sykmeldt() {
        val medArbeidsgiver = lagSykmeldtBruker(harArbeidsgiver = true)
        val utenArbeidsgiver = lagSykmeldtBruker(harArbeidsgiver = false)
        val ikkeSykmeldt = lagSykmeldtBruker().copy(sykmeldt = null)
        skrivOgVent(listOf(medArbeidsgiver, utenArbeidsgiver, ikkeSykmeldt))

        val kunIkkeSykmeldt = hentSykmeldte(filter = listOf(Sykmeldt.IKKE_SYKMELDT))
        val ikkeSykmeldtEllerMedArbeidsgiver = hentSykmeldte(
            filter = listOf(Sykmeldt.IKKE_SYKMELDT, Sykmeldt.ER_SYKMELDT_MED_ARBEIDSGIVER)
        )
        val alle = hentSykmeldte(filter = Sykmeldt.entries)

        assertThat(kunIkkeSykmeldt).containsExactly(ikkeSykmeldt.fnr)
        assertThat(ikkeSykmeldtEllerMedArbeidsgiver).containsExactlyInAnyOrder(ikkeSykmeldt.fnr, medArbeidsgiver.fnr)
        assertThat(alle).containsExactlyInAnyOrder(medArbeidsgiver.fnr, utenArbeidsgiver.fnr, ikkeSykmeldt.fnr)
    }

    private fun lagSykmeldtBruker(harArbeidsgiver: Boolean = true) = PortefoljebrukerOpensearchModell(
        aktoer_id = randomAktorId().get(),
        fnr = randomFnr().toString(),
        oppfolging = true,
        enhet_id = TEST_ENHET,
        veileder_id = TEST_VEILEDER_0,
        sykmeldt = SykmeldtForOpensearch(
            startdato = LocalDate.now().minusWeeks(2),
            sluttdato = LocalDate.now().plusWeeks(2),
            harArbeidsgiver = harArbeidsgiver
        )
    )

    private fun skrivOgVent(brukere: List<PortefoljebrukerOpensearchModell>) {
        skrivBrukereTilTestindeks(brukere)
        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == brukere.size }
    }

    private fun hentSykmeldte(
        filter: List<Sykmeldt> = Sykmeldt.entries
    ): List<String?> =
        opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            getFiltervalgDefaults().copy(sykmeldt = filter),
            null,
            null
        ).brukere.map { it.fnr }

    private fun skrivBrukereTilTestindeks(brukere: List<PortefoljebrukerOpensearchModell>) {
        opensearchIndexer.skrivBulkTilIndeks(BRUKERINDEKS_ALIAS, brukere)
    }
}
