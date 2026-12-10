package no.nav.pto.veilarbportefolje.opensearch

import no.nav.poao_tilgang.client.Decision.Deny
import no.nav.poao_tilgang.client.Decision.Permit
import no.nav.pto.veilarbportefolje.aap.domene.AapRettighetstype
import no.nav.pto.veilarbportefolje.auth.PoaoTilgangWrapper
import no.nav.pto.veilarbportefolje.dagpenger.domene.DagpengerRettighetstype
import no.nav.pto.veilarbportefolje.domene.EnsligeForsorgereOvergangsstonad
import no.nav.pto.veilarbportefolje.domene.HuskelappForBruker
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge.STIGENDE
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge.SYNKENDE
import no.nav.pto.veilarbportefolje.domene.Statsborgerskap
import no.nav.pto.veilarbportefolje.domene.YtelseMapping
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.BarnUnder18Aar
import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg
import no.nav.pto.veilarbportefolje.domene.filtervalg.YtelseAapArena
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.ArbeidssoekerregisteretForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.DagpengerForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.OpplysningerOmArbeidssoekerForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SykmeldtForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.UforetrygdForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.UngdomsprogramForOpensearch
import no.nav.pto.veilarbportefolje.hendelsesfilter.Hendelse
import no.nav.pto.veilarbportefolje.hendelsesfilter.Kategori
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.opensearch.domene.Endring
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.gjeldende14aVedtak.GjeldendeVedtak14a
import no.nav.pto.veilarbportefolje.persononinfo.barnUnder18Aar.BarnUnder18AarData
import no.nav.pto.veilarbportefolje.sisteendring.SisteEndringsKategori
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakshendelse
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakstype
import no.nav.pto.veilarbportefolje.tiltakspenger.domene.TiltakspengerRettighet
import no.nav.pto.veilarbportefolje.util.DateUtils.toIsoUTC
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.vedtakstotte.Hovedmal
import no.nav.pto.veilarbportefolje.vedtakstotte.Innsatsgruppe
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito.`when`
import org.opensearch.action.admin.indices.refresh.RefreshRequest
import org.opensearch.client.RequestOptions
import org.opensearch.client.RestHighLevelClient
import org.springframework.beans.factory.annotation.Autowired
import java.net.URI
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.*

private typealias Bruker = PortefoljebrukerOpensearchModell

class OpensearchSorteringTest @Autowired constructor(
    private val opensearchService: OpensearchService,
    private val poaoTilgangWrapper: PoaoTilgangWrapper,
    private val restHighLevelClient: RestHighLevelClient,
) : EndToEndTest() {

    private lateinit var enhet: String

    @BeforeEach
    fun setup() {
        enhet = randomNavKontor().value
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode6()).thenReturn(Deny("", ""))
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode7()).thenReturn(Deny("", ""))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("feltsorteringer")
    fun `feltsortering - brukere uten verdi havner sist i begge rekkefolger`(case: Sorteringscase) {
        val (lav, hoy, uten) = skrivLavHoyOgUten(case)

        assertThat(hentFnr(case.felt, STIGENDE)).containsExactly(lav.fnr, hoy.fnr, uten.fnr)
        assertThat(hentFnr(case.felt, SYNKENDE)).containsExactly(hoy.fnr, lav.fnr, uten.fnr)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("datosorteringer")
    fun `datosortering - brukere uten dato havner sist ved stigende og forst ved synkende`(case: Sorteringscase) {
        val (lav, hoy, uten) = skrivLavHoyOgUten(case)

        assertThat(hentFnr(case.felt, STIGENDE)).containsExactly(lav.fnr, hoy.fnr, uten.fnr)
        assertThat(hentFnr(case.felt, SYNKENDE)).containsExactly(uten.fnr, hoy.fnr, lav.fnr)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("datosorteringerMedTommeForst")
    fun `datosortering - brukere uten dato havner forst ved stigende og sist ved synkende`(case: Sorteringscase) {
        val (lav, hoy, uten) = skrivLavHoyOgUten(case)

        assertThat(hentFnr(case.felt, STIGENDE)).containsExactly(uten.fnr, lav.fnr, hoy.fnr)
        assertThat(hentFnr(case.felt, SYNKENDE)).containsExactly(hoy.fnr, lav.fnr, uten.fnr)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sorteringerSomKreverFilter")
    fun `sortering som avhenger av valgt filter`(case: Sorteringscase) {
        val lav = bruker(oppsett = case.lavVerdi)
        val hoy = bruker(oppsett = case.hoyVerdi)
        skrivOgVent(hoy, lav)

        assertThat(hentFnr(case.felt, STIGENDE, case.filtervalg)).containsExactly(lav.fnr, hoy.fnr)
        assertThat(hentFnr(case.felt, SYNKENDE, case.filtervalg)).containsExactly(hoy.fnr, lav.fnr)
    }

    @Test
    fun `skal sortere pa aktorId nar sorteringsfelt ikke er satt`() {
        val bruker3 = bruker(aktoerId = "3000000000000")
        val bruker1 = bruker(aktoerId = "1000000000000")
        val bruker2 = bruker(aktoerId = "2000000000000")
        skrivOgVent(bruker3, bruker1, bruker2)

        val resultat = hentFnr(Sorteringsfelt.IKKE_SATT, Sorteringsrekkefolge.IKKE_SATT)

        assertThat(resultat).containsExactly(bruker1.fnr, bruker2.fnr, bruker3.fnr)
    }

    @Test
    fun `skal sortere pa aktorId stigende nar flere brukere har lik verdi`() {
        val bruker2 = bruker(aktoerId = "2000000000000") { etternavn = "Lik" }
        val bruker1 = bruker(aktoerId = "1000000000000") { etternavn = "Lik" }
        skrivOgVent(bruker2, bruker1)

        assertThat(hentFnr(Sorteringsfelt.ETTERNAVN, STIGENDE)).containsExactly(bruker1.fnr, bruker2.fnr)
        assertThat(hentFnr(Sorteringsfelt.ETTERNAVN, SYNKENDE)).containsExactly(bruker1.fnr, bruker2.fnr)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("standardsorteringer")
    fun `standardsortering basert pa valgt filter`(case: Sorteringscase) {
        val tidlig = bruker(aktoerId = "2000000000000", oppsett = case.lavVerdi)
        val sen = bruker(aktoerId = "1000000000000", oppsett = case.hoyVerdi)
        skrivOgVent(sen, tidlig)

        val resultat = hentFnr(Sorteringsfelt.IKKE_SATT, Sorteringsrekkefolge.IKKE_SATT, case.filtervalg)

        assertThat(resultat).containsExactly(tidlig.fnr, sen.fnr)
    }

    @Test
    fun `valgte aktiviteter - sorterer pa tidligste utlopsdato blant valgte aktiviteter`() {
        val tidligst = bruker {
            aktiviteter = setOf("egen", "mote")
            aktivitet_egen_utlopsdato = toIsoUTC(SEN)
            aktivitet_mote_utlopsdato = toIsoUTC(TIDLIG)
        }
        val senest = bruker {
            aktiviteter = setOf("egen")
            aktivitet_egen_utlopsdato = toIsoUTC(MIDT)
        }
        val utenUtlopsdato = bruker {
            aktiviteter = setOf("egen")
            aktivitet_egen_utlopsdato = null
            aktivitet_mote_utlopsdato = null
        }
        skrivOgVent(utenUtlopsdato, senest, tidligst)
        val filtervalg = getFiltervalgDefaults().copy(
            aktiviteterForenklet = listOf(AktivitetFilterverdier.EGEN, AktivitetFilterverdier.MOTE)
        )

        assertThat(hentFnr(Sorteringsfelt.VALGTE_AKTIVITETER, STIGENDE, filtervalg))
            .containsExactly(tidligst.fnr, senest.fnr, utenUtlopsdato.fnr)
        assertThat(hentFnr(Sorteringsfelt.VALGTE_AKTIVITETER, SYNKENDE, filtervalg))
            .containsExactly(senest.fnr, tidligst.fnr, utenUtlopsdato.fnr)
    }

    @Test
    fun `i avtalt aktivitet - sorterer pa tidligste utlopsdato blant alle aktiviteter`() {
        val tidligst = bruker {
            aktivitet_egen_utlopsdato = toIsoUTC(SEN)
            aktivitet_mote_utlopsdato = toIsoUTC(TIDLIG)
        }
        val senest = bruker { aktivitet_egen_utlopsdato = toIsoUTC(MIDT) }
        val utenAktivitet = bruker()
        skrivOgVent(utenAktivitet, senest, tidligst)

        assertThat(hentFnr(Sorteringsfelt.I_AVTALT_AKTIVITET, STIGENDE))
            .containsExactly(tidligst.fnr, senest.fnr, utenAktivitet.fnr)
        assertThat(hentFnr(Sorteringsfelt.I_AVTALT_AKTIVITET, SYNKENDE))
            .containsExactly(utenAktivitet.fnr, senest.fnr, tidligst.fnr)
    }

    @Test
    fun `aap rettighetsperiode - sorterer pa hoyeste av maxtid og unntak`() {
        val hoyesteUnntak = bruker {
            aapmaxtiduke = 5
            aapunntakukerigjen = 20
        }
        val kunMaxtid = bruker { aapmaxtiduke = 10 }
        val utenAap = bruker()
        skrivOgVent(hoyesteUnntak, kunMaxtid, utenAap)

        assertThat(hentFnr(Sorteringsfelt.AAP_RETTIGHETSPERIODE, STIGENDE))
            .containsExactly(utenAap.fnr, kunMaxtid.fnr, hoyesteUnntak.fnr)
        assertThat(hentFnr(Sorteringsfelt.AAP_RETTIGHETSPERIODE, SYNKENDE))
            .containsExactly(hoyesteUnntak.fnr, kunMaxtid.fnr, utenAap.fnr)
    }

    @Test
    fun `aap vurderingsfrist ordinar - dato for maxtid, brukere uten noen av delene forst`() {
        val senDato = bruker {
            ytelse = YtelseMapping.AAP_MAXTID.name
            aapordinerutlopsdato = SEN_DATO
        }
        val tidligDato = bruker {
            ytelse = YtelseMapping.AAP_MAXTID.name
            aapordinerutlopsdato = TIDLIG_DATO
        }
        val kunMaxtid = bruker {
            ytelse = YtelseMapping.AAP_MAXTID.name
            aapmaxtiduke = 10
        }
        val utenDatoOgMaxtid = bruker { ytelse = YtelseMapping.AAP_MAXTID.name }
        skrivOgVent(senDato, tidligDato, kunMaxtid, utenDatoOgMaxtid)
        val filtervalg = getFiltervalgDefaults().copy(ytelseAapArena = listOf(YtelseAapArena.HAR_AAP_ORDINAR))

        assertThat(hentFnr(Sorteringsfelt.AAP_VURDERINGSFRIST, STIGENDE, filtervalg))
            .containsExactly(utenDatoOgMaxtid.fnr, tidligDato.fnr, senDato.fnr, kunMaxtid.fnr)
    }

    @Test
    fun `aap vurderingsfrist unntak - sorterer pa utlopsdato, brukere uten dato forst`() {
        val senDato = bruker {
            ytelse = YtelseMapping.AAP_UNNTAK.name
            utlopsdato = toIsoUTC(SEN)
        }
        val tidligDato = bruker {
            ytelse = YtelseMapping.AAP_UNNTAK.name
            utlopsdato = toIsoUTC(TIDLIG)
        }
        val utenDato = bruker { ytelse = YtelseMapping.AAP_UNNTAK.name }
        skrivOgVent(senDato, tidligDato, utenDato)
        val filtervalg = getFiltervalgDefaults().copy(ytelseAapArena = listOf(YtelseAapArena.HAR_AAP_UNNTAK))

        assertThat(hentFnr(Sorteringsfelt.AAP_VURDERINGSFRIST, STIGENDE, filtervalg))
            .containsExactly(utenDato.fnr, tidligDato.fnr, senDato.fnr)
    }

    @Test
    fun `dagpenger stans - lopende dagpenger regnes som langt frem i tid, uten dagpenger alltid sist`() {
        val tidligStans = bruker { dagpenger = DagpengerForOpensearch(harDagpenger = true, datoStans = TIDLIG_DATO) }
        val senStans = bruker { dagpenger = DagpengerForOpensearch(harDagpenger = true, datoStans = SEN_DATO) }
        val lopende = bruker { dagpenger = DagpengerForOpensearch(harDagpenger = true) }
        val utenDagpenger = bruker()
        skrivOgVent(utenDagpenger, lopende, senStans, tidligStans)

        assertThat(hentFnr(Sorteringsfelt.DAGPENGER_STANS, STIGENDE))
            .containsExactly(tidligStans.fnr, senStans.fnr, lopende.fnr, utenDagpenger.fnr)
        assertThat(hentFnr(Sorteringsfelt.DAGPENGER_STANS, SYNKENDE))
            .containsExactly(lopende.fnr, senStans.fnr, tidligStans.fnr, utenDagpenger.fnr)
    }

    @ParameterizedTest(name = "kode 6: {0}, kode 7: {1}")
    @MethodSource("barnUnder18Tilganger")
    fun `barn under 18 - sorterer pa antall barn veileder har tilgang til`(
        tilgangKode6: Boolean,
        tilgangKode7: Boolean,
        forventetRekkefolge: List<String>
    ) {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode6()).thenReturn(if (tilgangKode6) Permit else Deny("", ""))
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode7()).thenReturn(if (tilgangKode7) Permit else Deny("", ""))
        val brukere = mapOf(
            "A" to barn(null, null, null),
            "B" to barn(null, null, "6", "19"),
            "C" to barn(null, "7", "7", "7", "7"),
        ).map { (navn, barn) -> navn to bruker { barn_under_18_aar = barn } }.toMap()
        skrivOgVent(*brukere.values.toTypedArray())
        val filtervalg = getFiltervalgDefaults().copy(barnUnder18Aar = listOf(BarnUnder18Aar.HAR_BARN_UNDER_18_AAR))

        val resultat = hentFnr(Sorteringsfelt.BARN_UNDER_18_AR, STIGENDE, filtervalg)

        assertThat(resultat).containsExactlyElementsOf(forventetRekkefolge.map { brukere.getValue(it).fnr })
    }

    @Test
    fun `alle sorteringsfelt skal kunne brukes i begge rekkefolger`() {
        val alleCaser = feltsorteringer() + datosorteringer() + datosorteringerMedTommeForst()
        skrivOgVent(*alleCaser.map { bruker(oppsett = it.lavVerdi) }.toTypedArray())

        val feilendeSorteringsfelt = Sorteringsfelt.entries.flatMap { felt ->
            listOf(STIGENDE, SYNKENDE).mapNotNull { rekkefolge ->
                runCatching { hentFnr(felt, rekkefolge) }.exceptionOrNull()?.let { "$felt $rekkefolge" }
            }
        }

        assertThat(feilendeSorteringsfelt).isEmpty()
    }

    private fun skrivLavHoyOgUten(case: Sorteringscase): Triple<Bruker, Bruker, Bruker> {
        val lav = bruker(oppsett = case.lavVerdi)
        val hoy = bruker(oppsett = case.hoyVerdi)
        val uten = bruker()
        skrivOgVent(uten, hoy, lav)
        return Triple(lav, hoy, uten)
    }

    private fun bruker(aktoerId: String = randomAktorId().get(), oppsett: Bruker.() -> Unit = {}) = Bruker(
        aktoer_id = aktoerId,
        fnr = randomFnr().get(),
        oppfolging = true,
        enhet_id = enhet,
    ).apply(oppsett)

    private fun skrivOgVent(vararg brukere: Bruker) {
        opensearchIndexer.skrivBulkTilIndeks(BRUKERINDEKS_ALIAS, brukere.toList())
        restHighLevelClient.indices().refresh(RefreshRequest(BRUKERINDEKS_ALIAS), RequestOptions.DEFAULT)
    }

    private fun hentFnr(
        felt: Sorteringsfelt,
        rekkefolge: Sorteringsrekkefolge,
        filtervalg: Filtervalg = getFiltervalgDefaults()
    ): List<String?> =
        opensearchService.hentUsensurerteBrukereFraIndeks(enhet, Optional.empty(), rekkefolge, felt, filtervalg, null, null)
            .brukere.map { it.fnr }

    class Sorteringscase(
        val felt: Sorteringsfelt,
        val lavVerdi: Bruker.() -> Unit,
        val hoyVerdi: Bruker.() -> Unit,
        val filtervalg: Filtervalg = getFiltervalgDefaults(),
        private val navn: String = felt.name,
    ) {
        override fun toString() = navn
    }

    companion object {
        private val TIDLIG_DATO = LocalDate.of(2025, 1, 1)
        private val SEN_DATO = LocalDate.of(2025, 6, 1)
        private val TIDLIG = ZonedDateTime.of(2025, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC)
        private val MIDT = ZonedDateTime.of(2025, 3, 1, 0, 0, 0, 0, ZoneOffset.UTC)
        private val SEN = ZonedDateTime.of(2025, 6, 1, 0, 0, 0, 0, ZoneOffset.UTC)

        private fun case(felt: Sorteringsfelt, lav: Bruker.() -> Unit, hoy: Bruker.() -> Unit) =
            Sorteringscase(felt, lav, hoy)

        private fun huskelapp(frist: LocalDate? = null, kommentar: String? = null, endretDato: LocalDate? = null) =
            HuskelappForBruker(frist, kommentar, endretDato, "Z123456", UUID.randomUUID().toString(), "0301")

        private fun enslig(
            vedtaksperiodetype: String? = null,
            harAktivitetsplikt: Boolean? = null,
            utlopsdato: LocalDate? = null,
            yngsteBarnsFodselsdato: LocalDate? = null
        ) = EnsligeForsorgereOvergangsstonad(vedtaksperiodetype, harAktivitetsplikt, utlopsdato, yngsteBarnsFodselsdato)

        private fun vedtak14a(
            innsatsgruppe: Innsatsgruppe = Innsatsgruppe.STANDARD_INNSATS,
            hovedmal: Hovedmal = Hovedmal.SKAFFE_ARBEID,
            fattetDato: ZonedDateTime = TIDLIG
        ) = GjeldendeVedtak14a(innsatsgruppe, hovedmal, fattetDato)

        private fun tiltakshendelse(opprettet: ZonedDateTime = TIDLIG, tekst: String = "tekst") =
            Tiltakshendelse(UUID.randomUUID(), opprettet.toLocalDateTime(), tekst, "lenke", Tiltakstype.ARBFORB, null)

        private fun hendelse(dato: ZonedDateTime = TIDLIG, datoFrist: ZonedDateTime? = null, beskrivelseEnum: String? = null) =
            Hendelse.HendelseInnhold(
                beskrivelse = "beskrivelse",
                beskrivelseEnum = beskrivelseEnum,
                dato = dato,
                datoFrist = datoFrist,
                lenke = URI("https://nav.no").toURL(),
                detaljer = null
            )

        private fun ungdomsprogram(
            fraOgMed: LocalDate = TIDLIG_DATO,
            tilOgMed: LocalDate = TIDLIG_DATO,
            maksdato: LocalDate = TIDLIG_DATO,
            harForlengetPeriode: Boolean = false
        ) = UngdomsprogramForOpensearch(fraOgMed, tilOgMed, maksdato, harForlengetPeriode)

        private fun sykmeldt(
            startdato: LocalDate = TIDLIG_DATO,
            sluttdato: LocalDate = TIDLIG_DATO,
            harArbeidsgiver: Boolean = false
        ) = SykmeldtForOpensearch(startdato, sluttdato, harArbeidsgiver)

        private fun barn(vararg diskresjonskoder: String?) = diskresjonskoder.map { BarnUnder18AarData(10, it) }

        @JvmStatic
        fun feltsorteringer() = listOf(
            case(Sorteringsfelt.ETTERNAVN, { etternavn = "A" }, { etternavn = "B" }),
            case(Sorteringsfelt.OPPFOLGING_STARTET, { oppfolging_startdato = toIsoUTC(TIDLIG) }, { oppfolging_startdato = toIsoUTC(SEN) }),
            case(Sorteringsfelt.UTLOPSDATO, { utlopsdato = toIsoUTC(TIDLIG) }, { utlopsdato = toIsoUTC(SEN) }),
            case(Sorteringsfelt.VEILEDER_IDENT, { veileder_id = "A123456" }, { veileder_id = "B123456" }),
            case(Sorteringsfelt.DAGPENGER_UTLOP_UKE, { dagputlopuke = 1 }, { dagputlopuke = 2 }),
            case(Sorteringsfelt.DAGPENGER_PERM_UTLOP_UKE, { permutlopuke = 1 }, { permutlopuke = 2 }),
            case(Sorteringsfelt.AAP_TYPE, { ytelse = YtelseMapping.AAP_MAXTID.name }, { ytelse = YtelseMapping.AAP_UNNTAK.name }),
            case(Sorteringsfelt.AAP_MAXTID_UKE, { aapmaxtiduke = 1 }, { aapmaxtiduke = 2 }),
            case(Sorteringsfelt.AAP_UNNTAK_UKER_IGJEN, { aapunntakukerigjen = 1 }, { aapunntakukerigjen = 2 }),
            case(
                Sorteringsfelt.AAP_KELVIN_RETTIGHETSTYPE,
                { aap_kelvin_rettighetstype = AapRettighetstype.BISTANDSBEHOV },
                { aap_kelvin_rettighetstype = AapRettighetstype.STUDENT }),
            case(
                Sorteringsfelt.TILTAKSPENGER_RETTIGHET,
                { tiltakspenger_rettighet = TiltakspengerRettighet.TILTAKSPENGER },
                { tiltakspenger_rettighet = TiltakspengerRettighet.TILTAKSPENGER_OG_BARNETILLEGG }),
            case(
                Sorteringsfelt.DAGPENGER_RETTIGHETSTYPE,
                { dagpenger = DagpengerForOpensearch(rettighetstype = DagpengerRettighetstype.DAGPENGER_ARBEIDSSOKER_ORDINAER) },
                { dagpenger = DagpengerForOpensearch(rettighetstype = DagpengerRettighetstype.DAGPENGER_PERMITTERING_ORDINAER) }),
            case(
                Sorteringsfelt.DAGPENGER_ANTALL_RESTERENDE_DAGER,
                { dagpenger = DagpengerForOpensearch(antallResterendeDager = 10) },
                { dagpenger = DagpengerForOpensearch(antallResterendeDager = 20) }),
            case(
                Sorteringsfelt.UNGDSOMPROGRAM_RETTIGHET,
                { ungdomsprogram = ungdomsprogram(harForlengetPeriode = false) },
                { ungdomsprogram = ungdomsprogram(harForlengetPeriode = true) }),
            case(
                Sorteringsfelt.UFORETRYGD_UFOREGRAD,
                { uforetrygd = UforetrygdForOpensearch(TIDLIG_DATO, 50) },
                { uforetrygd = UforetrygdForOpensearch(TIDLIG_DATO, 100) }),
            case(
                Sorteringsfelt.SYKMELDT_HAR_ARBEIDSGIVER,
                { sykmeldt = sykmeldt(harArbeidsgiver = false) },
                { sykmeldt = sykmeldt(harArbeidsgiver = true) }),
            case(Sorteringsfelt.VENTER_PA_SVAR_FRA_NAV, { venterpasvarfranav = toIsoUTC(TIDLIG) }, { venterpasvarfranav = toIsoUTC(SEN) }),
            case(Sorteringsfelt.VENTER_PA_SVAR_FRA_BRUKER, { venterpasvarfrabruker = toIsoUTC(TIDLIG) }, { venterpasvarfrabruker = toIsoUTC(SEN) }),
            case(Sorteringsfelt.UTLOPTE_AKTIVITETER, { nyesteutlopteaktivitet = toIsoUTC(TIDLIG) }, { nyesteutlopteaktivitet = toIsoUTC(SEN) }),
            case(Sorteringsfelt.STARTDATO_FOR_AVTALT_AKTIVITET, { aktivitet_start = toIsoUTC(TIDLIG) }, { aktivitet_start = toIsoUTC(SEN) }),
            case(Sorteringsfelt.NESTE_STARTDATO_FOR_AVTALT_AKTIVITET, { neste_aktivitet_start = toIsoUTC(TIDLIG) }, { neste_aktivitet_start = toIsoUTC(SEN) }),
            case(Sorteringsfelt.FORRIGE_DATO_FOR_AVTALT_AKTIVITET, { forrige_aktivitet_start = toIsoUTC(TIDLIG) }, { forrige_aktivitet_start = toIsoUTC(SEN) }),
            case(
                Sorteringsfelt.GJELDENDE_VEDTAK_14A_INNSATSGRUPPE,
                { gjeldendeVedtak14a = vedtak14a(innsatsgruppe = Innsatsgruppe.SITUASJONSBESTEMT_INNSATS) },
                { gjeldendeVedtak14a = vedtak14a(innsatsgruppe = Innsatsgruppe.STANDARD_INNSATS) }),
            case(
                Sorteringsfelt.GJELDENDE_VEDTAK_14A_HOVEDMAL,
                { gjeldendeVedtak14a = vedtak14a(hovedmal = Hovedmal.BEHOLDE_ARBEID) },
                { gjeldendeVedtak14a = vedtak14a(hovedmal = Hovedmal.SKAFFE_ARBEID) }),
            case(
                Sorteringsfelt.GJELDENDE_VEDTAK_14A_VEDTAKSDATO,
                { gjeldendeVedtak14a = vedtak14a(fattetDato = TIDLIG) },
                { gjeldendeVedtak14a = vedtak14a(fattetDato = SEN) }),
            case(Sorteringsfelt.UTKAST_14A_STATUS, { utkast_14a_status = "A" }, { utkast_14a_status = "B" }),
            case(Sorteringsfelt.UTKAST_14A_STATUS_ENDRET, { utkast_14a_status_endret = toIsoUTC(TIDLIG) }, { utkast_14a_status_endret = toIsoUTC(SEN) }),
            case(Sorteringsfelt.UTKAST_14A_ANSVARLIG_VEILEDER, { utkast_14a_ansvarlig_veileder = "A" }, { utkast_14a_ansvarlig_veileder = "B" }),
            case(Sorteringsfelt.FODELAND, { foedelandFulltNavn = "Albania" }, { foedelandFulltNavn = "Belgia" }),
            case(
                Sorteringsfelt.STATSBORGERSKAP,
                { hovedStatsborgerskap = Statsborgerskap("Albania", TIDLIG_DATO, null) },
                { hovedStatsborgerskap = Statsborgerskap("Belgia", TIDLIG_DATO, null) }),
            case(
                Sorteringsfelt.STATSBORGERSKAP_GYLDIG_FRA,
                { hovedStatsborgerskap = Statsborgerskap("Norge", TIDLIG_DATO, null) },
                { hovedStatsborgerskap = Statsborgerskap("Norge", SEN_DATO, null) }),
            case(Sorteringsfelt.TOLKEBEHOV_SIST_OPPDATERT, { tolkBehovSistOppdatert = TIDLIG_DATO }, { tolkBehovSistOppdatert = SEN_DATO }),
            case(Sorteringsfelt.BOSTED_KOMMUNE, { kommunenummer = "0301" }, { kommunenummer = "1103" }),
            case(Sorteringsfelt.BOSTED_BYDEL, { bydelsnummer = "030101" }, { bydelsnummer = "030102" }),
            case(Sorteringsfelt.BOSTED_SIST_OPPDATERT, { bostedSistOppdatert = TIDLIG_DATO }, { bostedSistOppdatert = SEN_DATO }),
            case(Sorteringsfelt.CV_SVARFRIST, { neste_svarfrist_stilling_fra_nav = TIDLIG_DATO }, { neste_svarfrist_stilling_fra_nav = SEN_DATO }),
            case(
                Sorteringsfelt.ENSLIGE_FORSORGERE_VEDTAKSPERIODETYPE,
                { enslige_forsorgere_overgangsstonad = enslig(vedtaksperiodetype = "Forlengelse") },
                { enslige_forsorgere_overgangsstonad = enslig(vedtaksperiodetype = "Hovedperiode") }),
            case(
                Sorteringsfelt.ENSLIGE_FORSORGERE_AKTIVITETSPLIKT,
                { enslige_forsorgere_overgangsstonad = enslig(harAktivitetsplikt = false) },
                { enslige_forsorgere_overgangsstonad = enslig(harAktivitetsplikt = true) }),
            case(
                Sorteringsfelt.UTDANNING_OG_SITUASJON_SIST_ENDRET,
                { arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(TIDLIG_DATO, opplysninger = OpplysningerOmArbeidssoekerForOpensearch(opplysningerSistSendtInnDato = TIDLIG_DATO)) },
                { arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(TIDLIG_DATO, opplysninger = OpplysningerOmArbeidssoekerForOpensearch(opplysningerSistSendtInnDato = SEN_DATO)) }),
            case(Sorteringsfelt.HUSKELAPP, { huskelapp = huskelapp(frist = TIDLIG_DATO) }, { huskelapp = huskelapp(frist = SEN_DATO) }),
            case(Sorteringsfelt.HUSKELAPP_FRIST, { huskelapp = huskelapp(frist = TIDLIG_DATO) }, { huskelapp = huskelapp(frist = SEN_DATO) }),
            case(Sorteringsfelt.HUSKELAPP_KOMMENTAR, { huskelapp = huskelapp(kommentar = "A") }, { huskelapp = huskelapp(kommentar = "B") }),
            case(Sorteringsfelt.FARGEKATEGORI, { fargekategori = "FARGEKATEGORI_A" }, { fargekategori = "FARGEKATEGORI_B" }),
            case(
                Sorteringsfelt.TILTAKSHENDELSE_DATO_OPPRETTET,
                { tiltakshendelse = tiltakshendelse(opprettet = TIDLIG) },
                { tiltakshendelse = tiltakshendelse(opprettet = SEN) }),
            case(
                Sorteringsfelt.TILTAKSHENDELSE_TEKST,
                { tiltakshendelse = tiltakshendelse(tekst = "A") },
                { tiltakshendelse = tiltakshendelse(tekst = "B") }),
        )

        @JvmStatic
        fun datosorteringer() = listOf(
            case(Sorteringsfelt.TILDELT_TIDSPUNKT, { tildelt_tidspunkt = TIDLIG.toLocalDateTime() }, { tildelt_tidspunkt = SEN.toLocalDateTime() }),
            case(Sorteringsfelt.MOTER_MED_NAV_IDAG, { alle_aktiviteter_mote_startdato = toIsoUTC(TIDLIG) }, { alle_aktiviteter_mote_startdato = toIsoUTC(SEN) }),
            case(Sorteringsfelt.MOTESTATUS, { aktivitet_mote_startdato = toIsoUTC(TIDLIG) }, { aktivitet_mote_startdato = toIsoUTC(SEN) }),
            case(Sorteringsfelt.AAP_KELVIN_TOM_VEDTAKSDATO, { aap_kelvin_tom_vedtaksdato = TIDLIG_DATO }, { aap_kelvin_tom_vedtaksdato = SEN_DATO }),
            case(Sorteringsfelt.AAP_KELVIN_MAKSDATO, { aap_kelvin_maksdato = TIDLIG_DATO }, { aap_kelvin_maksdato = SEN_DATO }),
            case(Sorteringsfelt.TILTAKSPENGER_VEDTAKSDATO_TOM, { tiltakspenger_vedtaksdato_tom = TIDLIG_DATO }, { tiltakspenger_vedtaksdato_tom = SEN_DATO }),
            case(Sorteringsfelt.UNGDOMSPROGRAM_STARTDATO, { ungdomsprogram = ungdomsprogram(fraOgMed = TIDLIG_DATO) }, { ungdomsprogram = ungdomsprogram(fraOgMed = SEN_DATO) }),
            case(Sorteringsfelt.UNGDOMSPROGRAM_SLUTTDATO, { ungdomsprogram = ungdomsprogram(tilOgMed = TIDLIG_DATO) }, { ungdomsprogram = ungdomsprogram(tilOgMed = SEN_DATO) }),
            case(Sorteringsfelt.UNGDSOMPROGRAM_MAKSDATO, { ungdomsprogram = ungdomsprogram(maksdato = TIDLIG_DATO) }, { ungdomsprogram = ungdomsprogram(maksdato = SEN_DATO) }),
            case(Sorteringsfelt.UFORETRYGD_VIRKNINGSDATO, { uforetrygd = UforetrygdForOpensearch(TIDLIG_DATO, 50) }, { uforetrygd = UforetrygdForOpensearch(SEN_DATO, 50) }),
            case(Sorteringsfelt.SYKMELDT_STARTDATO, { sykmeldt = sykmeldt(startdato = TIDLIG_DATO) }, { sykmeldt = sykmeldt(startdato = SEN_DATO) }),
            case(Sorteringsfelt.SYKMELDT_SLUTTDATO, { sykmeldt = sykmeldt(sluttdato = TIDLIG_DATO) }, { sykmeldt = sykmeldt(sluttdato = SEN_DATO) }),
            case(
                Sorteringsfelt.ARBEIDSSOEKERREGISTERET_PERIODE_STARTDATO,
                { arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(periodeStartDato = TIDLIG_DATO) },
                { arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(periodeStartDato = SEN_DATO) }),
            case(
                Sorteringsfelt.ARBEIDSSOEKERREGISTERET_PERIODE_AVSLUTTETDATO,
                { arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(TIDLIG_DATO, periodeAvsluttetDato = TIDLIG_DATO) },
                { arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(TIDLIG_DATO, periodeAvsluttetDato = SEN_DATO) }),
            case(Sorteringsfelt.HUSKELAPP_SIST_ENDRET, { huskelapp = huskelapp(endretDato = TIDLIG_DATO) }, { huskelapp = huskelapp(endretDato = SEN_DATO) }),
        )

        @JvmStatic
        fun datosorteringerMedTommeForst() = listOf(
            case(
                Sorteringsfelt.ENSLIGE_FORSORGERE_UTLOP_YTELSE,
                { enslige_forsorgere_overgangsstonad = enslig(utlopsdato = TIDLIG_DATO) },
                { enslige_forsorgere_overgangsstonad = enslig(utlopsdato = SEN_DATO) }),
            case(
                Sorteringsfelt.ENSLIGE_FORSORGERE_OM_BARNET,
                { enslige_forsorgere_overgangsstonad = enslig(yngsteBarnsFodselsdato = TIDLIG_DATO) },
                { enslige_forsorgere_overgangsstonad = enslig(yngsteBarnsFodselsdato = SEN_DATO) }),
        )

        @JvmStatic
        fun sorteringerSomKreverFilter(): List<Sorteringscase> {
            fun hendelsecase(
                felt: Sorteringsfelt,
                filter: Brukerstatus,
                kategori: Kategori,
                lav: Hendelse.HendelseInnhold,
                hoy: Hendelse.HendelseInnhold
            ) = Sorteringscase(
                felt = felt,
                lavVerdi = { hendelser = mapOf(kategori to lav) },
                hoyVerdi = { hendelser = mapOf(kategori to hoy) },
                filtervalg = getFiltervalgDefaults().copy(ferdigfilterListe = listOf(filter)),
                navn = "$felt med filter $filter",
            )

            return listOf(
                hendelsecase(Sorteringsfelt.FILTERHENDELSE_DATO, Brukerstatus.UTGATTE_VARSEL, Kategori.UTGATT_VARSEL, hendelse(dato = TIDLIG), hendelse(dato = SEN)),
                hendelsecase(Sorteringsfelt.FILTERHENDELSE_DATO, Brukerstatus.UDELT_SAMTALEREFERAT, Kategori.UDELT_SAMTALEREFERAT, hendelse(dato = TIDLIG), hendelse(dato = SEN)),
                hendelsecase(Sorteringsfelt.FILTERHENDELSE_DATO, Brukerstatus.KANDIDAT_FOR_UTMELDING, Kategori.KANDIDAT_FOR_UTMELDING, hendelse(dato = TIDLIG), hendelse(dato = SEN)),
                hendelsecase(Sorteringsfelt.FILTERHENDELSE_DATO, Brukerstatus.CV_KAN_DELES_STILLING_FRA_NAV, Kategori.SAMTYKKE_TIL_CVDELING, hendelse(dato = TIDLIG), hendelse(dato = SEN)),
                hendelsecase(Sorteringsfelt.FILTERHENDELSE_DATO_FRIST, Brukerstatus.KANDIDAT_FOR_UTMELDING, Kategori.KANDIDAT_FOR_UTMELDING, hendelse(datoFrist = TIDLIG), hendelse(datoFrist = SEN)),
                hendelsecase(Sorteringsfelt.FILTERHENDELSE_DATO_FRIST, Brukerstatus.CV_KAN_DELES_STILLING_FRA_NAV, Kategori.SAMTYKKE_TIL_CVDELING, hendelse(datoFrist = TIDLIG), hendelse(datoFrist = SEN)),
                hendelsecase(Sorteringsfelt.FILTERHENDELSE_BESKRIVELSE_ENUM, Brukerstatus.KANDIDAT_FOR_UTMELDING, Kategori.KANDIDAT_FOR_UTMELDING, hendelse(beskrivelseEnum = "AAA"), hendelse(beskrivelseEnum = "BBB")),
                Sorteringscase(
                    felt = Sorteringsfelt.TOLKESPRAK,
                    lavVerdi = { talespraaktolk = "ARA" },
                    hoyVerdi = { talespraaktolk = "POL" },
                    filtervalg = getFiltervalgDefaults().copy(tolkebehov = listOf("TALESPRAAKTOLK")),
                    navn = "TOLKESPRAK med filter TALESPRAAKTOLK",
                ),
                Sorteringscase(
                    felt = Sorteringsfelt.TOLKESPRAK,
                    lavVerdi = { tegnspraaktolk = "ARA" },
                    hoyVerdi = { tegnspraaktolk = "POL" },
                    filtervalg = getFiltervalgDefaults().copy(tolkebehov = listOf("TEGNSPRAAKTOLK")),
                    navn = "TOLKESPRAK med filter TEGNSPRAAKTOLK",
                ),
                Sorteringscase(
                    felt = Sorteringsfelt.SISTE_ENDRING_DATO,
                    lavVerdi = { siste_endringer = mapOf(SisteEndringsKategori.MAL.name to Endring(tidspunkt = toIsoUTC(TIDLIG))) },
                    hoyVerdi = { siste_endringer = mapOf(SisteEndringsKategori.MAL.name to Endring(tidspunkt = toIsoUTC(SEN))) },
                    filtervalg = getFiltervalgDefaults().copy(sisteEndringKategori = SisteEndringsKategori.MAL.name),
                ),
            )
        }

        @JvmStatic
        fun standardsorteringer() = listOf(
            Sorteringscase(
                felt = Sorteringsfelt.IKKE_SATT,
                lavVerdi = { tiltakshendelse = tiltakshendelse(opprettet = TIDLIG) },
                hoyVerdi = { tiltakshendelse = tiltakshendelse(opprettet = SEN) },
                filtervalg = getFiltervalgDefaults().copy(ferdigfilterListe = listOf(Brukerstatus.TILTAKSHENDELSER)),
                navn = "TILTAKSHENDELSER sorteres pa opprettet",
            ),
            Sorteringscase(
                felt = Sorteringsfelt.IKKE_SATT,
                lavVerdi = { hendelser = mapOf(Kategori.UTGATT_VARSEL to hendelse(dato = TIDLIG)) },
                hoyVerdi = { hendelser = mapOf(Kategori.UTGATT_VARSEL to hendelse(dato = SEN)) },
                filtervalg = getFiltervalgDefaults().copy(ferdigfilterListe = listOf(Brukerstatus.UTGATTE_VARSEL)),
                navn = "UTGATTE_VARSEL sorteres pa hendelsesdato",
            ),
            Sorteringscase(
                felt = Sorteringsfelt.IKKE_SATT,
                lavVerdi = { gjeldendeVedtak14a = vedtak14a(fattetDato = TIDLIG) },
                hoyVerdi = { gjeldendeVedtak14a = vedtak14a(fattetDato = SEN) },
                filtervalg = getFiltervalgDefaults().copy(gjeldendeVedtak14a = listOf("HAR_14A_VEDTAK")),
                navn = "gjeldende vedtak 14a sorteres pa vedtaksdato",
            ),
        )

        // A: 3 barn uten diskresjonskode. B: 2 uten, 1 kode 6 og 1 kode 19. C: 1 uten og 4 kode 7.
        @JvmStatic
        fun barnUnder18Tilganger() = listOf(
            Arguments.of(false, false, listOf("C", "B", "A")),
            Arguments.of(true, false, listOf("C", "A", "B")),
            Arguments.of(false, true, listOf("B", "A", "C")),
            Arguments.of(true, true, listOf("A", "B", "C")),
        )
    }
}
