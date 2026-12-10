package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.dagpenger.domene.DagpengerRettighetstype
import no.nav.pto.veilarbportefolje.domene.EnsligeForsorgereOvergangsstonad
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.YtelseMapping
import no.nav.pto.veilarbportefolje.domene.filtervalg.*
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.DagpengerForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.UforetrygdForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.UngdomsprogramForOpensearch
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDate
import java.util.*

class OpensearchServiceIntYtelsefilterTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    private lateinit var enhet: String
    private lateinit var veileder: String

    @BeforeEach
    fun setup() {
        enhet = randomNavKontor().value
        veileder = randomVeilederId().value!!
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ytelsefiltre")
    fun `ytelsefilter skal kun returnere brukere med riktig ytelse`(case: Ytelsecase) {
        val treff = case.treff.map(::lagBruker)
        val ikkeTreff = case.ikkeTreff.map(::lagBruker)
        skrivTilIndeksOgRefresh(treff + ikkeTreff)

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            enhet,
            Optional.of(veileder),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            case.filtervalg,
            null,
            null
        )

        assertThat(response.antall).isEqualTo(treff.size)
        assertThat(response.brukere.map { it.fnr }).containsExactlyInAnyOrderElementsOf(treff.map { it.fnr })
    }

    private fun lagBruker(oppsett: PortefoljebrukerOpensearchModell.() -> Unit) = PortefoljebrukerOpensearchModell(
        aktoer_id = randomAktorId().get(),
        fnr = randomFnr().toString(),
        oppfolging = true,
        enhet_id = enhet,
        veileder_id = veileder,
    ).apply(oppsett)

    class Ytelsecase(
        private val navn: String,
        val filtervalg: Filtervalg,
        val treff: List<PortefoljebrukerOpensearchModell.() -> Unit>,
        val ikkeTreff: List<PortefoljebrukerOpensearchModell.() -> Unit>,
    ) {
        override fun toString() = navn
    }

    companion object {
        private fun dagpenger(harDagpenger: Boolean, rettighetstype: DagpengerRettighetstype?, dager: Int?) =
            DagpengerForOpensearch(harDagpenger = harDagpenger, rettighetstype = rettighetstype, antallResterendeDager = dager)

        private fun ungdomsprogram() = UngdomsprogramForOpensearch(
            fraOgMed = LocalDate.now().minusMonths(1),
            tilOgMed = null,
            maksdato = LocalDate.now().plusMonths(12),
            harForlengetPeriode = false
        )

        private fun uforetrygd() = UforetrygdForOpensearch(virkningsdato = LocalDate.now().minusMonths(1), uforegrad = 60)

        @JvmStatic
        fun ytelsefiltre() = listOf(
            Ytelsecase(
                "AAP i Arena",
                getFiltervalgDefaults().copy(
                    ytelseAapArena = listOf(YtelseAapArena.HAR_AAP_ORDINAR, YtelseAapArena.HAR_AAP_UNNTAK)
                ),
                treff = listOf({ ytelse = "AAP_UNNTAK" }, { ytelse = "AAP_MAXTID" }),
                ikkeTreff = listOf { ytelse = "ORDINARE_DAGPENGER" },
            ),
            Ytelsecase(
                "AAP i Kelvin",
                getFiltervalgDefaults().copy(
                    ytelseAapKelvin = listOf(YtelseAapKelvin.HAR_AAP)
                ),
                treff = listOf { aap_kelvin = true },
                ikkeTreff = listOf { aap_kelvin = false },
            ),
            Ytelsecase(
                "Tiltakspenger i TPSAK",
                getFiltervalgDefaults().copy(
                    ytelseTiltakspenger = listOf(YtelseTiltakspenger.HAR_TILTAKSPENGER)
                ),
                treff = listOf { tiltakspenger = true },
                ikkeTreff = listOf { tiltakspenger = false },
            ),
            Ytelsecase(
                "Tiltakspenger i Arena",
                getFiltervalgDefaults().copy(
                    ytelseTiltakspengerArena = listOf(YtelseTiltakspengerArena.HAR_TILTAKSPENGER)
                ),
                treff = listOf { ytelse = "TILTAKSPENGER" },
                ikkeTreff = listOf { ytelse = "ORDINARE_DAGPENGER" },
            ),
            Ytelsecase(
                "Dagpenger i DPSAK",
                getFiltervalgDefaults().copy(
                    ytelseDagpenger = listOf(
                        YtelseDagpenger.HAR_DAGPENGER_ORDINAER,
                        YtelseDagpenger.HAR_DAGPENGER_MED_PERMITTERING
                    )
                ),
                treff = listOf(
                    { dagpenger = dagpenger(true, DagpengerRettighetstype.DAGPENGER_ARBEIDSSOKER_ORDINAER, 100) },
                    { dagpenger = dagpenger(true, DagpengerRettighetstype.DAGPENGER_PERMITTERING_ORDINAER, 120) },
                ),
                ikkeTreff = listOf(
                    { dagpenger = dagpenger(false, DagpengerRettighetstype.DAGPENGER_PERMITTERING_ORDINAER, 0) },
                    { dagpenger = dagpenger(true, DagpengerRettighetstype.DAGPENGER_PERMITTERING_FISKEINDUSTRI, 140) },
                    { dagpenger = null },
                ),
            ),
            Ytelsecase(
                "Dagpenger i Arena",
                getFiltervalgDefaults().copy(
                    ytelseDagpengerArena = listOf(
                        YtelseDagpengerArena.HAR_DAGPENGER_ORDINAER,
                        YtelseDagpengerArena.HAR_DAGPENGER_MED_PERMITTERING,
                        YtelseDagpengerArena.HAR_DAGPENGER_MED_PERMITTERING_FISKEINDUSTRI,
                        YtelseDagpengerArena.HAR_DAGPENGER_LONNSGARANTIMIDLER
                    )
                ),
                treff = listOf(
                    { ytelse = YtelseMapping.ORDINARE_DAGPENGER.name },
                    { ytelse = YtelseMapping.DAGPENGER_MED_PERMITTERING.name },
                    { ytelse = YtelseMapping.DAGPENGER_MED_PERMITTERING_FISKEINDUSTRI.name },
                    { ytelse = YtelseMapping.LONNSGARANTIMIDLER_DAGPENGER.name },
                ),
                ikkeTreff = listOf { ytelse = "TILTAKSPENGER" },
            ),
            Ytelsecase(
                "Ungdomsprogram",
                getFiltervalgDefaults().copy(
                    ytelseUngdomsprogram = listOf(YtelseUngdomsprogram.HAR_UNGDOMSPROGRAMYTELSE)
                ),
                treff = listOf { ungdomsprogram = ungdomsprogram() },
                ikkeTreff = listOf { ungdomsprogram = null },
            ),
            Ytelsecase(
                "Uføretrygd",
                getFiltervalgDefaults().copy(
                    ytelseUforetrygd = listOf(YtelseUforetrygd.HAR_UFORETRYGD)
                ),
                treff = listOf { uforetrygd = uforetrygd() },
                ikkeTreff = listOf { uforetrygd = null },
            ),
            Ytelsecase(
                "Ingen ytelser",
                getFiltervalgDefaults().copy(
                    ingenYtelser = listOf(IngenYtelser.HAR_INGEN_YTELSER)
                ),
                treff = listOf {
                    aap_kelvin = false
                    tiltakspenger = false
                    dagpenger = dagpenger(false, null, null)
                    ungdomsprogram = null
                    uforetrygd = null
                    enslige_forsorgere_overgangsstonad = null
                    ytelse = null
                },
                ikkeTreff = listOf(
                    { ytelse = YtelseMapping.AAP_MAXTID.name },
                    { aap_kelvin = true },
                    { tiltakspenger = true },
                    { dagpenger = dagpenger(true, DagpengerRettighetstype.DAGPENGER_ARBEIDSSOKER_ORDINAER, 100) },
                    { ungdomsprogram = ungdomsprogram() },
                    { uforetrygd = uforetrygd() },
                    {
                        enslige_forsorgere_overgangsstonad = EnsligeForsorgereOvergangsstonad(
                            "Hovedperiode",
                            true,
                            LocalDate.now().plusMonths(4),
                            LocalDate.now().minusMonths(2)
                        )
                    },
                ),
            ),
        )
    }
}
