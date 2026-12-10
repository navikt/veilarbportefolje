package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.dagpenger.domene.DagpengerRettighetstype
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.EnsligeForsorgereOvergangsstonad
import no.nav.pto.veilarbportefolje.domene.YtelseMapping
import no.nav.pto.veilarbportefolje.domene.filtervalg.*
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.DagpengerForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.UforetrygdForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.UngdomsprogramForOpensearch
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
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
import java.time.LocalDate
import java.util.*

class OpensearchServiceIntYtelsefilterTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    private lateinit var TEST_ENHET: String
    private lateinit var TEST_VEILEDER_0: String
    private lateinit var LITE_PRIVILEGERT_VEILEDER: String

    @BeforeEach
    fun setup() {
        TEST_ENHET = randomNavKontor().value
        TEST_VEILEDER_0 = randomVeilederId().value!!
        LITE_PRIVILEGERT_VEILEDER = randomVeilederId().value!!
    }

    @Test
    fun skal_hente_ut_brukere_som_gaar_paa_arbeidsavklaringspenger_behandlet_i_arena() {
        val brukerMedAAPUnntak = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            ytelse = "AAP_UNNTAK",
        )

        val brukerMedAAPOrdinar = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            ytelse = "AAP_MAXTID",
        )

        val brukerUtenAAP = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            ytelse = "ORDINARE_DAGPENGER",
        )


        val liste = listOf(brukerMedAAPOrdinar, brukerUtenAAP, brukerMedAAPUnntak)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            ytelseAapArena = listOf(YtelseAapArena.HAR_AAP_ORDINAR, YtelseAapArena.HAR_AAP_UNNTAK)
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(2)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedAAPUnntak.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedAAPOrdinar.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.doesNotContain(brukerUtenAAP.fnr)
    }

    @Test
    fun skal_hente_ut_brukere_som_gaar_paa_arbeidsavklaringspenger_behandlet_i_kelvin() {
        val brukerMedAAP = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            aap_kelvin = true,
        )

        val brukerUtenAAP = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            aap_kelvin = false,
        )


        val liste = listOf(brukerMedAAP, brukerUtenAAP)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            ytelseAapKelvin = listOf(YtelseAapKelvin.HAR_AAP)
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedAAP.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.doesNotContain(brukerUtenAAP.fnr)
    }

    @Test
    fun skal_hente_ut_brukere_som_gaar_paa_tiltakspenger_behandlet_i_tpsak() {
        val brukerMedTiltakspenger = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            tiltakspenger = true,
        )

        val brukerUtenTiltakspenger = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            tiltakspenger = false,
        )


        val liste = listOf(brukerMedTiltakspenger, brukerUtenTiltakspenger)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            ytelseTiltakspenger = listOf(YtelseTiltakspenger.HAR_TILTAKSPENGER)
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedTiltakspenger.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }
            .doesNotContain(brukerUtenTiltakspenger.fnr)
    }

    @Test
    fun skal_hente_ut_brukere_som_gaar_paa_tiltakspenger_behandlet_i_arena() {
        val brukerMedTiltakspenger = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            ytelse = "TILTAKSPENGER",
        )

        val brukerUtenTiltakspenger = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            ytelse = "ORDINARE_DAGPENGER",
        )


        val liste = listOf(brukerMedTiltakspenger, brukerUtenTiltakspenger)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            ytelseTiltakspengerArena = listOf(YtelseTiltakspengerArena.HAR_TILTAKSPENGER)
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedTiltakspenger.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedTiltakspenger.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }
            .doesNotContain(brukerUtenTiltakspenger.fnr)
    }


    @Test
    fun skal_hente_ut_brukere_som_gaar_paa_dagpenger_behandlet_i_dpsak() {
        val dagpenger = DagpengerForOpensearch(
            harDagpenger = true,
            rettighetstype = DagpengerRettighetstype.DAGPENGER_ARBEIDSSOKER_ORDINAER,
            antallResterendeDager = 100,
        )
        val dagpengerPermittering = DagpengerForOpensearch(
            harDagpenger = true,
            rettighetstype = DagpengerRettighetstype.DAGPENGER_PERMITTERING_ORDINAER,
            antallResterendeDager = 120,
        )
        val dagpengerPermitteringIkkeAktivYtelse = DagpengerForOpensearch(
            harDagpenger = false,
            rettighetstype = DagpengerRettighetstype.DAGPENGER_PERMITTERING_ORDINAER,
            antallResterendeDager = 0,
        )
        val dagpengerFiske = DagpengerForOpensearch(
            harDagpenger = true,
            rettighetstype = DagpengerRettighetstype.DAGPENGER_PERMITTERING_FISKEINDUSTRI,
            antallResterendeDager = 140,
        )

        val brukerMedDagpenger = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            dagpenger = dagpenger,
        )
        val brukerMedDagpengerPermittert = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            dagpenger = dagpengerPermittering,
        )
        val brukerMedDagpengerIkkeAktivYtelse = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            dagpenger = dagpengerPermitteringIkkeAktivYtelse,
        )

        val brukerMedDagpengerFiske = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            dagpenger = dagpengerFiske,
        )

        val brukerUtenDagpenger = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            dagpenger = null
        )

        val liste = listOf(
            brukerMedDagpenger,
            brukerMedDagpengerPermittert,
            brukerMedDagpengerIkkeAktivYtelse,
            brukerMedDagpengerFiske,
            brukerUtenDagpenger
        )
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ytelseDagpenger = listOf(
                YtelseDagpenger.HAR_DAGPENGER_ORDINAER,
                YtelseDagpenger.HAR_DAGPENGER_MED_PERMITTERING
            )
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(2)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedDagpenger.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedDagpengerPermittert.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }
            .doesNotContain(brukerMedDagpengerFiske.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.doesNotContain(brukerUtenDagpenger.fnr)
    }


    @Test
    fun skal_hente_ut_brukere_som_gaar_paa_dagpenger_behandlet_i_arena() {
        val brukerMedDagpenger = PortefoljebrukerOpensearchModell()
        brukerMedDagpenger.aktoer_id = randomAktorId().get()
        brukerMedDagpenger.fnr = randomFnr().toString()
        brukerMedDagpenger.oppfolging = true
        brukerMedDagpenger.enhet_id = TEST_ENHET
        brukerMedDagpenger.veileder_id = TEST_VEILEDER_0
        brukerMedDagpenger.ytelse = YtelseMapping.ORDINARE_DAGPENGER.name

        val brukerMedDagpengerPerm = PortefoljebrukerOpensearchModell()
        brukerMedDagpengerPerm.aktoer_id = randomAktorId().get()
        brukerMedDagpengerPerm.fnr = randomFnr().toString()
        brukerMedDagpengerPerm.oppfolging = true
        brukerMedDagpengerPerm.enhet_id = TEST_ENHET
        brukerMedDagpengerPerm.veileder_id = TEST_VEILEDER_0
        brukerMedDagpengerPerm.ytelse = YtelseMapping.DAGPENGER_MED_PERMITTERING.name

        val brukerMedDagpengerFiske = PortefoljebrukerOpensearchModell()
        brukerMedDagpengerFiske.aktoer_id = randomAktorId().get()
        brukerMedDagpengerFiske.fnr = randomFnr().toString()
        brukerMedDagpengerFiske.oppfolging = true
        brukerMedDagpengerFiske.enhet_id = TEST_ENHET
        brukerMedDagpengerFiske.veileder_id = TEST_VEILEDER_0
        brukerMedDagpengerFiske.ytelse = YtelseMapping.DAGPENGER_MED_PERMITTERING_FISKEINDUSTRI.name

        val brukerMedDagpengerLønn = PortefoljebrukerOpensearchModell()
        brukerMedDagpengerLønn.aktoer_id = randomAktorId().get()
        brukerMedDagpengerLønn.fnr = randomFnr().toString()
        brukerMedDagpengerLønn.oppfolging = true
        brukerMedDagpengerLønn.enhet_id = TEST_ENHET
        brukerMedDagpengerLønn.veileder_id = TEST_VEILEDER_0
        brukerMedDagpengerLønn.ytelse = YtelseMapping.LONNSGARANTIMIDLER_DAGPENGER.name

        val brukerUtenDagpenger = PortefoljebrukerOpensearchModell()
        brukerUtenDagpenger.aktoer_id = randomAktorId().get()
        brukerUtenDagpenger.fnr = randomFnr().toString()
        brukerUtenDagpenger.oppfolging = true
        brukerUtenDagpenger.enhet_id = TEST_ENHET
        brukerUtenDagpenger.veileder_id = TEST_VEILEDER_0
        brukerUtenDagpenger.ytelse = "TILTAKSPENGER"


        val liste = listOf(
            brukerMedDagpenger,
            brukerUtenDagpenger,
            brukerMedDagpengerPerm,
            brukerMedDagpengerFiske,
            brukerMedDagpengerLønn
        )
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ferdigfilterListe = emptyList(),
            ytelseDagpengerArena = listOf(
                YtelseDagpengerArena.HAR_DAGPENGER_ORDINAER,
                YtelseDagpengerArena.HAR_DAGPENGER_MED_PERMITTERING,
                YtelseDagpengerArena.HAR_DAGPENGER_MED_PERMITTERING_FISKEINDUSTRI,
                YtelseDagpengerArena.HAR_DAGPENGER_LONNSGARANTIMIDLER
            )
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(4)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedDagpenger.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedDagpengerPerm.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedDagpengerFiske.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedDagpengerLønn.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.doesNotContain(brukerUtenDagpenger.fnr)
    }


    @Test
    fun skal_hente_ut_brukere_som_gaar_paa_undomsprogrammet() {
        val brukerMedUngdomsprogram = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            ungdomsprogram = UngdomsprogramForOpensearch(
                fraOgMed = LocalDate.now().minusMonths(1),
                tilOgMed = null,
                maksdato = LocalDate.now().plusMonths(12),
                harForlengetPeriode = false
            )
        )

        val brukerUtenUngdomsprogram = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            ungdomsprogram = null,
        )

        val liste = listOf(brukerMedUngdomsprogram, brukerUtenUngdomsprogram)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ytelseUngdomsprogram = listOf(YtelseUngdomsprogram.HAR_UNGDOMSPROGRAMYTELSE)
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedUngdomsprogram.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }
            .doesNotContain(brukerUtenUngdomsprogram.fnr)
    }


    @Test
    fun skal_hente_ut_brukere_som_har_uforetrygd() {
        val brukerMedUforetrygd = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            uforetrygd = UforetrygdForOpensearch(virkningsdato = LocalDate.now().minusMonths(1), uforegrad = 60)
        )

        val brukerUtenUforetrygd = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
            uforetrygd = null,
        )

        val liste = listOf(brukerMedUforetrygd, brukerUtenUforetrygd)
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ytelseUforetrygd = listOf(YtelseUforetrygd.HAR_UFORETRYGD)
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.contains(brukerMedUforetrygd.fnr)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }
            .doesNotContain(brukerUtenUforetrygd.fnr)
    }

    @Test
    fun skal_hente_ut_brukere_som_ikke_har_noen_ytelser() {
        fun lagBruker() = PortefoljebrukerOpensearchModell(
            aktoer_id = randomAktorId().get(),
            fnr = randomFnr().toString(),
            oppfolging = true,
            enhet_id = TEST_ENHET,
            veileder_id = TEST_VEILEDER_0,
        )

        val brukerUtenYtelser = lagBruker().copy(
            aap_kelvin = false,
            tiltakspenger = false,
            dagpenger = DagpengerForOpensearch(
                harDagpenger = false,
                rettighetstype = null,
                antallResterendeDager = null
            ),
            ungdomsprogram = null,
            uforetrygd = null,
            enslige_forsorgere_overgangsstonad = null,
            ytelse = null
        )
        val brukerMedArenaYtelse = lagBruker().copy(ytelse = YtelseMapping.AAP_MAXTID.name)
        val brukerMedAapKelvin = lagBruker().copy(aap_kelvin = true)
        val brukerMedTiltakspenger = lagBruker().copy(tiltakspenger = true)
        val brukerMedDagpenger = lagBruker().copy(
            dagpenger = DagpengerForOpensearch(
                harDagpenger = true,
                rettighetstype = DagpengerRettighetstype.DAGPENGER_ARBEIDSSOKER_ORDINAER,
                antallResterendeDager = 100
            )
        )
        val brukerMedUngdomsprogram = lagBruker().copy(
            ungdomsprogram = UngdomsprogramForOpensearch(
                fraOgMed = LocalDate.now().minusMonths(1),
                tilOgMed = null,
                maksdato = LocalDate.now().plusMonths(12),
                harForlengetPeriode = false
            )
        )
        val brukerMedUforetrygd = lagBruker().copy(
            uforetrygd = UforetrygdForOpensearch(virkningsdato = LocalDate.now().minusMonths(1), uforegrad = 60)
        )
        val brukerMedOvergangsstonad = lagBruker().copy(
            enslige_forsorgere_overgangsstonad = EnsligeForsorgereOvergangsstonad(
                "Hovedperiode",
                true,
                LocalDate.now().plusMonths(4),
                LocalDate.now().minusMonths(2)
            )
        )

        val liste = listOf(
            brukerUtenYtelser,
            brukerMedArenaYtelse,
            brukerMedAapKelvin,
            brukerMedTiltakspenger,
            brukerMedDagpenger,
            brukerMedUngdomsprogram,
            brukerMedUforetrygd,
            brukerMedOvergangsstonad
        )
        skrivBrukereTilTestindeks(liste)

        OpensearchTestClient.pollOpensearchUntil { opensearchTestClient.countDocuments() == liste.size }

        val filterValg = getFiltervalgDefaults().copy(
            ingenYtelser = listOf(IngenYtelser.HAR_INGEN_YTELSER)
        )

        val response = opensearchService.hentUsensurerteBrukereFraIndeks(
            TEST_ENHET,
            Optional.of(TEST_VEILEDER_0),
            Sorteringsrekkefolge.IKKE_SATT,
            Sorteringsfelt.IKKE_SATT,
            filterValg,
            null,
            null
        )

        Assertions.assertThat(response.antall).isEqualTo(1)
        Assertions.assertThat(response.brukere).extracting<String> { it.fnr }.containsExactly(brukerUtenYtelser.fnr)
    }








    private fun skrivBrukereTilTestindeks(brukere: List<PortefoljebrukerOpensearchModell>) {
        opensearchIndexer.skrivBulkTilIndeks(BRUKERINDEKS_ALIAS, listOf(*brukere.toTypedArray()))
    }
}
