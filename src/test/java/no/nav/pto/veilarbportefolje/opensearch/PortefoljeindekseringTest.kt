package no.nav.pto.veilarbportefolje.opensearch

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.aap.domene.AapRettighetstype
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.domene.Profileringsresultat
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.domene.Utdanning
import no.nav.pto.veilarbportefolje.config.ApplicationConfigTest
import no.nav.pto.veilarbportefolje.dagpenger.domene.DagpengerRettighetstype
import no.nav.pto.veilarbportefolje.domene.EnsligeForsorgereOvergangsstonad
import no.nav.pto.veilarbportefolje.domene.HuskelappForBruker
import no.nav.pto.veilarbportefolje.domene.Kjonn
import no.nav.pto.veilarbportefolje.domene.Statsborgerskap
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.*
import no.nav.pto.veilarbportefolje.hendelsesfilter.Hendelse
import no.nav.pto.veilarbportefolje.hendelsesfilter.Kategori
import no.nav.pto.veilarbportefolje.opensearch.domene.Endring
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.gjeldende14aVedtak.GjeldendeVedtak14a
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository
import no.nav.pto.veilarbportefolje.persononinfo.PdlPersonRepository
import no.nav.pto.veilarbportefolje.persononinfo.barnUnder18Aar.BarnUnder18AarData
import no.nav.pto.veilarbportefolje.persononinfo.domene.PDLIdent
import no.nav.pto.veilarbportefolje.persononinfo.domene.PDLPerson
import no.nav.pto.veilarbportefolje.postgres.BrukerRepositoryV2
import no.nav.pto.veilarbportefolje.postgres.PostgresOpensearchMapper
import no.nav.pto.veilarbportefolje.postgres.PostgresOpensearchMapperV2
import no.nav.pto.veilarbportefolje.postgres.PostgresYtelserMapper
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakshendelse
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakstype
import no.nav.pto.veilarbportefolje.tiltakspenger.domene.TiltakspengerRettighet
import no.nav.pto.veilarbportefolje.vedtakstotte.Hovedmal
import no.nav.pto.veilarbportefolje.vedtakstotte.Innsatsgruppe
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.opensearch.action.DocWriteRequest
import org.opensearch.action.bulk.BulkItemResponse
import org.opensearch.action.bulk.BulkRequest
import org.opensearch.action.bulk.BulkResponse
import org.opensearch.action.index.IndexRequest
import org.opensearch.action.index.IndexResponse
import org.opensearch.client.RequestOptions
import org.opensearch.client.RestHighLevelClient
import org.opensearch.core.index.shard.ShardId
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.net.URI
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.reflect.full.memberProperties

@SpringBootTest(classes = [ApplicationConfigTest::class])
class PortefoljeindekseringTest {

    @Autowired
    private lateinit var db: JdbcTemplate

    private lateinit var statusRepository: PortefoljeindekseringStatusRepository

    @Autowired
    private lateinit var brukerRepositoryV2: BrukerRepositoryV2

    @Autowired
    private lateinit var opensearchIndexer: OpensearchIndexer

    @Autowired
    private lateinit var oppfolgingRepositoryV2: OppfolgingRepositoryV2

    @Autowired
    private lateinit var pdlIdentRepository: PdlIdentRepository

    @Autowired
    private lateinit var pdlPersonRepository: PdlPersonRepository

    @BeforeEach
    fun ryddTabeller() {
        statusRepository = PortefoljeindekseringStatusRepository(db)
        db.update("DELETE FROM PORTEFOLJEINDEKSERING_STATUS")
        db.update("DELETE FROM OPPFOLGING_DATA")
        db.update("DELETE FROM BRUKER_IDENTER")
        db.update("DELETE FROM BRUKER_DATA")
    }

    @Test
    fun `utgangsdata til jobb kjørt gir riktig opensearch-dokument og status INDEKSERT`() {
        val aktorId = opprettAktivBruker(fnr = "11111111111", fornavn = "Ola", etternavn = "Nordmann")
        val client = mock(RestHighLevelClient::class.java)
        val bulkCaptor = stubVellykketBulk(client)

        val service = PortefoljeindekseringService(
            statusRepository = statusRepository,
            brukerRepositoryV2 = brukerRepositoryV2,
            opensearchIndexer = opensearchIndexer,
            restHighLevelClient = client,
            meterRegistry = SimpleMeterRegistry(),
        )
        service.indekserAktiveBrukere()

        val indexRequest = bulkCaptor.value.requests().single() as IndexRequest
        val dokument = indexRequest.sourceAsMap()
        assertThat(indexRequest.id()).isEqualTo(aktorId.get())
        assertThat(dokument["aktoer_id"]).isEqualTo(aktorId.get())
        assertThat(dokument["fornavn"]).isEqualTo("Ola")
        assertThat(dokument["etternavn"]).isEqualTo("Nordmann")

        val status = db.queryForObject(
            "SELECT STATUS FROM PORTEFOLJEINDEKSERING_STATUS WHERE AKTORID = ?",
            String::class.java,
            aktorId.get(),
        )
        assertThat(status).isEqualTo(IndekseringStatus.INDEKSERT.name)
    }

    @Test
    fun `jobb kjøres bare for brukere under oppfølging og sletter avsluttede brukere`() {
        val aktivAktor = opprettAktivBruker(fnr = "22222222222", fornavn = "Kari", etternavn = "Aktiv")
        val avsluttetAktor = AktorId.of("9999999999999")
        db.update(
            "INSERT INTO PORTEFOLJEINDEKSERING_STATUS (AKTORID, STATUS, ANTALL_FORSOK) VALUES (?, ?, 0)",
            avsluttetAktor.get(),
            IndekseringStatus.INDEKSERT.name,
        )

        val client = mock(RestHighLevelClient::class.java)
        val bulkCaptor = stubVellykketBulk(client)

        val service = PortefoljeindekseringService(
            statusRepository = statusRepository,
            brukerRepositoryV2 = brukerRepositoryV2,
            opensearchIndexer = opensearchIndexer,
            restHighLevelClient = client,
            meterRegistry = SimpleMeterRegistry(),
        )
        service.indekserAktiveBrukere()

        val indekserteIder = bulkCaptor.value.requests().map { it.id() }
        assertThat(indekserteIder).containsExactly(aktivAktor.get())

        val antallAvsluttet = db.queryForObject(
            "SELECT COUNT(*) FROM PORTEFOLJEINDEKSERING_STATUS WHERE AKTORID = ?",
            Int::class.java,
            avsluttetAktor.get(),
        )
        assertThat(antallAvsluttet).isEqualTo(0)
    }

    @Test
    fun `feilet bruker prøves inntil 3 ganger før status FEILET og metrikk økes`() {
        val vellykketAktor = opprettAktivBruker(fnr = "33333333333", fornavn = "Per", etternavn = "Ok")
        val feiletAktor = opprettAktivBruker(fnr = "44444444444", fornavn = "Pål", etternavn = "Feil")

        val client = mock(RestHighLevelClient::class.java)
        `when`(client.bulk(any(BulkRequest::class.java), any(RequestOptions::class.java))).thenAnswer { invocation ->
            val bulkRequest = invocation.getArgument<BulkRequest>(0)
            val items = bulkRequest.requests().mapIndexed { idx, req ->
                if (req.id() == feiletAktor.get()) {
                    BulkItemResponse(
                        idx,
                        DocWriteRequest.OpType.INDEX,
                        BulkItemResponse.Failure("brukerindeks", req.id(), RuntimeException("OpenSearch-feil")),
                    )
                } else {
                    BulkItemResponse(
                        idx,
                        DocWriteRequest.OpType.INDEX,
                        IndexResponse(ShardId("brukerindeks", "_na_", 0), req.id(), 1, 1, 1, true),
                    )
                }
            }.toTypedArray()
            BulkResponse(items, 5L)
        }

        val meterRegistry = SimpleMeterRegistry()
        val service = PortefoljeindekseringService(
            statusRepository = statusRepository,
            brukerRepositoryV2 = brukerRepositoryV2,
            opensearchIndexer = opensearchIndexer,
            restHighLevelClient = client,
            meterRegistry = meterRegistry,
        )
        service.indekserAktiveBrukere()

        val statusVellykket = db.queryForObject(
            "SELECT STATUS FROM PORTEFOLJEINDEKSERING_STATUS WHERE AKTORID = ?",
            String::class.java,
            vellykketAktor.get(),
        )
        val statusFeilet = db.queryForMap(
            "SELECT STATUS, ANTALL_FORSOK, SIST_FEILTYPE FROM PORTEFOLJEINDEKSERING_STATUS WHERE AKTORID = ?",
            feiletAktor.get(),
        )

        assertThat(statusVellykket).isEqualTo(IndekseringStatus.INDEKSERT.name)
        assertThat(statusFeilet["STATUS"]).isEqualTo(IndekseringStatus.FEILET.name)
        assertThat(statusFeilet["ANTALL_FORSOK"]).isEqualTo(3)
        assertThat(statusFeilet["SIST_FEILTYPE"]).isEqualTo(IndekseringFeiltype.OPENSEARCH_DOKUMENT_FEILET.name)
        assertThat(meterRegistry.get("veilarbportefolje.portefoljeindeksering.status.feilet").gauge().value())
            .isEqualTo(1.0)
    }

    @Test
    fun `person som mangler aktiv ident eller fnr får feiltype MANGLER_BRUKERDATA og teller i feilmetrikk`() {
        val aktorUtenIdent = AktorId.of("7777777777777")
        oppfolgingRepositoryV2.settUnderOppfolging(aktorUtenIdent, ZonedDateTime.now().minusDays(2), UUID.randomUUID())
        val gyldigAktor = opprettAktivBruker(fnr = "88888888888", fornavn = "Eva", etternavn = "Gyldig")

        val client = mock(RestHighLevelClient::class.java)
        val bulkCaptor = stubVellykketBulk(client)

        val meterRegistry = SimpleMeterRegistry()
        val service = PortefoljeindekseringService(
            statusRepository = statusRepository,
            brukerRepositoryV2 = brukerRepositoryV2,
            opensearchIndexer = opensearchIndexer,
            restHighLevelClient = client,
            meterRegistry = meterRegistry,
        )
        service.indekserAktiveBrukere()

        val statusUtenIdent = db.queryForMap(
            "SELECT STATUS, ANTALL_FORSOK, SIST_FEILTYPE FROM PORTEFOLJEINDEKSERING_STATUS WHERE AKTORID = ?",
            aktorUtenIdent.get(),
        )
        val statusGyldig = db.queryForObject(
            "SELECT STATUS FROM PORTEFOLJEINDEKSERING_STATUS WHERE AKTORID = ?",
            String::class.java,
            gyldigAktor.get(),
        )

        assertThat(bulkCaptor.allValues.flatMap { it.requests() }.map { it.id() }).containsExactly(gyldigAktor.get())
        assertThat(statusGyldig).isEqualTo(IndekseringStatus.INDEKSERT.name)
        assertThat(statusUtenIdent["STATUS"]).isEqualTo(IndekseringStatus.FEILET.name)
        assertThat(statusUtenIdent["ANTALL_FORSOK"]).isEqualTo(3)
        assertThat(statusUtenIdent["SIST_FEILTYPE"]).isEqualTo(IndekseringFeiltype.MANGLER_BRUKERDATA.name)
        assertThat(meterRegistry.get("veilarbportefolje.portefoljeindeksering.status.feilet").gauge().value())
            .isEqualTo(1.0)
    }

    @Test
    fun `dryRun oppdaterer status til INDEKSERT og fanger manglende brukerdata uten å kalle OpenSearch`() {
        val gyldigAktor = opprettAktivBruker(fnr = "88888888889", fornavn = "Liv", etternavn = "Dryrun")
        val aktorUtenIdent = AktorId.of("7777777777778")
        oppfolgingRepositoryV2.settUnderOppfolging(aktorUtenIdent, ZonedDateTime.now().minusDays(2), UUID.randomUUID())

        val client = mock(RestHighLevelClient::class.java)
        val meterRegistry = SimpleMeterRegistry()
        val service = PortefoljeindekseringService(
            statusRepository = statusRepository,
            brukerRepositoryV2 = brukerRepositoryV2,
            opensearchIndexer = opensearchIndexer,
            restHighLevelClient = client,
            meterRegistry = meterRegistry,
        )
        service.indekserAktiveBrukere(dryRun = true)

        verifyNoInteractions(client)

        val statusGyldig = db.queryForObject(
            "SELECT STATUS FROM PORTEFOLJEINDEKSERING_STATUS WHERE AKTORID = ?",
            String::class.java,
            gyldigAktor.get(),
        )
        val statusUtenIdent = db.queryForMap(
            "SELECT STATUS, ANTALL_FORSOK, SIST_FEILTYPE FROM PORTEFOLJEINDEKSERING_STATUS WHERE AKTORID = ?",
            aktorUtenIdent.get(),
        )

        assertThat(statusGyldig).isEqualTo(IndekseringStatus.INDEKSERT.name)
        assertThat(statusUtenIdent["STATUS"]).isEqualTo(IndekseringStatus.FEILET.name)
        assertThat(statusUtenIdent["ANTALL_FORSOK"]).isEqualTo(3)
        assertThat(statusUtenIdent["SIST_FEILTYPE"]).isEqualTo(IndekseringFeiltype.MANGLER_BRUKERDATA.name)
        assertThat(meterRegistry.get("veilarbportefolje.portefoljeindeksering.prosessert").counter().count())
            .isGreaterThan(0.0)
    }

    @Test
    fun `jobb avbrytes ved maks varighet og setter gjenværende brukere til FEILET`() {
        val aktor1 = opprettAktivBruker(fnr = "55555555555", fornavn = "Anne", etternavn = "Tidsavbrudd")
        val aktor2 = opprettAktivBruker(fnr = "66666666666", fornavn = "Bo", etternavn = "Tidsavbrudd")
        val client = mock(RestHighLevelClient::class.java)
        val meterRegistry = SimpleMeterRegistry()

        val service = PortefoljeindekseringService(
            statusRepository = statusRepository,
            brukerRepositoryV2 = brukerRepositoryV2,
            opensearchIndexer = opensearchIndexer,
            restHighLevelClient = client,
            meterRegistry = meterRegistry,
        )
        service.indekserAktiveBrukere(maksVarighet = Duration.ZERO)

        val statuser = db.queryForList(
            "SELECT AKTORID, STATUS, SIST_FEILTYPE FROM PORTEFOLJEINDEKSERING_STATUS ORDER BY AKTORID",
        )
        assertThat(statuser).hasSize(2)
        assertThat(statuser.map { it["AKTORID"] }).containsExactlyInAnyOrder(aktor1.get(), aktor2.get())
        assertThat(statuser).allSatisfy { rad ->
            assertThat(rad["STATUS"]).isEqualTo(IndekseringStatus.FEILET.name)
            assertThat(rad["SIST_FEILTYPE"]).isEqualTo(IndekseringFeiltype.MAKS_VARIGHET_OVERSKREDET.name)
        }
        assertThat(meterRegistry.get("veilarbportefolje.portefoljeindeksering.status.feilet").gauge().value())
            .isEqualTo(2.0)
    }

    @Test
    fun `gammel og ny indeksering gir identiske opensearch-dokumenter for flere brukere med alle felter satt`() {
        val bruker1 = opprettAktivBruker(fnr = "10101010101", fornavn = "Ola", etternavn = "Nordmann")
        val bruker2 = opprettAktivBruker(fnr = "20202020202", fornavn = "Kari", etternavn = "Hansen")
        val bruker3 = opprettAktivBruker(fnr = "30303030303", fornavn = "Per", etternavn = "Olsen")

        val modeller = listOf(
            lagPortefoljebrukerOpensearchModellMedAlleFelter(bruker1.get(), "10101010101", "Ola", "Nordmann"),
            lagPortefoljebrukerOpensearchModellMedAlleFelter(bruker2.get(), "20202020202", "Kari", "Hansen"),
            lagPortefoljebrukerOpensearchModellMedAlleFelter(bruker3.get(), "30303030303", "Per", "Olsen"),
        )
        modeller.forEach { modell ->
            PortefoljebrukerOpensearchModell::class.memberProperties.forEach { prop ->
                assertThat(prop.get(modell))
                    .describedAs("Felt '${prop.name}' i PortefoljebrukerOpensearchModell skal være satt")
                    .isNotNull()
            }
        }

        val mocketBrukerRepo = mock(BrukerRepositoryV2::class.java)
        `when`(mocketBrukerRepo.hentPortefoljeBrukereTilOpensearchModell(any())).thenReturn(modeller)

        val gammelClient = mock(RestHighLevelClient::class.java)
        val gammelCaptor = stubVellykketBulk(gammelClient)
        val gammelIndexer = OpensearchIndexer(
            gammelClient,
            mocketBrukerRepo,
            mock(PostgresOpensearchMapper::class.java),
            mock(PostgresYtelserMapper::class.java),
            mock(PostgresOpensearchMapperV2::class.java),
        )
        gammelIndexer.oppdaterAlleBrukereIOpensearch(listOf(bruker1, bruker2, bruker3))

        val nyClient = mock(RestHighLevelClient::class.java)
        val nyCaptor = stubVellykketBulk(nyClient)
        val nyIndexer = OpensearchIndexer(
            nyClient,
            mocketBrukerRepo,
            mock(PostgresOpensearchMapper::class.java),
            mock(PostgresYtelserMapper::class.java),
            mock(PostgresOpensearchMapperV2::class.java),
        )
        val nyService = PortefoljeindekseringService(
            statusRepository = statusRepository,
            brukerRepositoryV2 = mocketBrukerRepo,
            opensearchIndexer = nyIndexer,
            restHighLevelClient = nyClient,
            meterRegistry = SimpleMeterRegistry(),
        )
        nyService.indekserAktiveBrukere()

        val gamleDokumenter = gammelCaptor.value.requests()
            .filterIsInstance<IndexRequest>()
            .associate { it.id() to it.sourceAsMap() }
        val nyeDokumenter = nyCaptor.value.requests()
            .filterIsInstance<IndexRequest>()
            .associate { it.id() to it.sourceAsMap() }

        assertThat(nyeDokumenter.keys).containsExactlyInAnyOrderElementsOf(gamleDokumenter.keys)
        gamleDokumenter.forEach { (id, gammeltDokument) ->
            assertThat(nyeDokumenter[id]).isEqualTo(gammeltDokument)
        }
    }

    private fun stubVellykketBulk(client: RestHighLevelClient): ArgumentCaptor<BulkRequest> {
        val bulkCaptor = ArgumentCaptor.forClass(BulkRequest::class.java)
        `when`(client.bulk(bulkCaptor.capture(), any(RequestOptions::class.java))).thenAnswer { invocation ->
            val items = invocation.getArgument<BulkRequest>(0).requests().mapIndexed { idx, req ->
                BulkItemResponse(
                    idx,
                    DocWriteRequest.OpType.INDEX,
                    IndexResponse(ShardId("brukerindeks", "_na_", 0), req.id(), 1, 1, 1, true),
                )
            }.toTypedArray()
            BulkResponse(items, 4L)
        }
        return bulkCaptor
    }

    private fun lagPortefoljebrukerOpensearchModellMedAlleFelter(
        aktorId: String,
        fnr: String,
        fornavn: String,
        etternavn: String,
    ): PortefoljebrukerOpensearchModell {
        val naa = LocalDateTime.now()
        val iDag = LocalDate.now()
        return PortefoljebrukerOpensearchModell().apply {
            settPersonalia(aktorId, fnr, fornavn, etternavn, iDag)
            settOppfolging(naa)
            settArbeidssoeker(iDag)
            settAktiviteter()
            settYtelser(iDag)
            settDialog()
            settNavAnsatt(naa)
            settCv(iDag)
            settAnnet(fnr, iDag, naa)
        }
    }

    private fun PortefoljebrukerOpensearchModell.settPersonalia(
        aktorId: String,
        fnr: String,
        fornavn: String,
        etternavn: String,
        iDag: LocalDate,
    ) {
        aktoer_id = aktorId
        barn_under_18_aar = listOf(BarnUnder18AarData(5, "6"))
        bostedSistOppdatert = iDag
        bydelsnummer = "030101"
        diskresjonskode = "6"
        this.fnr = fnr
        er_doed = true
        this.fornavn = fornavn
        this.etternavn = etternavn
        fullt_navn = "$fornavn $etternavn"
        kjonn = "M"
        fodselsdag_i_mnd = 1
        fodselsdato = "1990-01-01"
        foedeland = "NOR"
        foedelandFulltNavn = "Norge"
        hovedStatsborgerskap = Statsborgerskap("NOR", iDag, iDag.plusYears(10))
        harUkjentBosted = true
        utenlandskAdresse = "Utenlandsgata 1"
        kommunenummer = "0301"
        landgruppe = "NORDEN"
        sikkerhetstiltak = "FYUS"
        talespraaktolk = "NO"
        tegnspraaktolk = "NO"
        tolkBehovSistOppdatert = iDag
    }

    private fun PortefoljebrukerOpensearchModell.settOppfolging(naa: LocalDateTime) {
        enhet_id = "0101"
        gjeldendeVedtak14a = GjeldendeVedtak14a(
            Innsatsgruppe.STANDARD_INNSATS,
            Hovedmal.SKAFFE_ARBEID,
            ZonedDateTime.now().minusDays(3),
        )
        kvalifiseringsgruppekode = "BATT"
        manuell_bruker = "N"
        ny_for_veileder = true
        oppfolging = true
        oppfolging_startdato = "2025-01-01T00:00:00Z"
        tildelt_tidspunkt = naa
        trenger_vurdering = true
        utkast_14a_ansvarlig_veileder = "Z123456"
        utkast_14a_status = "UTKAST"
        utkast_14a_status_endret = "2025-01-02T00:00:00Z"
        veileder_id = "Z123456"
    }

    private fun PortefoljebrukerOpensearchModell.settArbeidssoeker(iDag: LocalDate) {
        arbeidssoekerregisteret = ArbeidssoekerregisteretForOpensearch(
            periodeStartDato = iDag.minusDays(10),
            periodeAvsluttetDato = iDag.plusDays(30),
            opplysninger = OpplysningerOmArbeidssoekerForOpensearch(
                brukersSituasjoner = listOf("MISTET_JOBBEN"),
                utdanning = Utdanning.entries.first(),
                utdanningBestatt = "JA",
                utdanningGodkjent = "JA",
                opplysningerSistSendtInnDato = iDag.minusDays(2),
            ),
            profilering = ProfileringForOpensearch(
                profileringsResultat = Profileringsresultat.entries.first(),
            ),
        )
    }

    private fun PortefoljebrukerOpensearchModell.settAktiviteter() {
        aktivitet_behandling_utlopsdato = "2026-06-01T00:00:00Z"
        aktivitet_egen_utlopsdato = "2026-06-02T00:00:00Z"
        aktivitet_gruppeaktivitet_utlopsdato = "2026-06-03T00:00:00Z"
        aktivitet_ijobb_utlopsdato = "2026-06-04T00:00:00Z"
        aktivitet_mote_startdato = "2026-06-05T00:00:00Z"
        aktivitet_mote_utlopsdato = "2026-06-06T00:00:00Z"
        aktivitet_sokeavtale_utlopsdato = "2026-06-07T00:00:00Z"
        aktivitet_start = "2026-05-01T00:00:00Z"
        aktivitet_stilling_utlopsdato = "2026-06-08T00:00:00Z"
        aktivitet_tiltak_utlopsdato = "2026-06-09T00:00:00Z"
        aktivitet_utdanningaktivitet_utlopsdato = "2026-06-10T00:00:00Z"
        aktiviteter = setOf("STILLING", "MOTE")
        alleAktiviteter = setOf("STILLING", "MOTE", "EGEN")
        alle_aktiviteter_behandling_utlopsdato = "2026-06-01T00:00:00Z"
        alle_aktiviteter_egen_utlopsdato = "2026-06-02T00:00:00Z"
        alle_aktiviteter_ijobb_utlopsdato = "2026-06-04T00:00:00Z"
        alle_aktiviteter_mote_startdato = "2026-06-05T00:00:00Z"
        alle_aktiviteter_mote_utlopsdato = "2026-06-06T00:00:00Z"
        alle_aktiviteter_sokeavtale_utlopsdato = "2026-06-07T00:00:00Z"
        alle_aktiviteter_stilling_utlopsdato = "2026-06-08T00:00:00Z"
        forrige_aktivitet_start = "2026-04-01T00:00:00Z"
        neste_aktivitet_start = "2026-07-01T00:00:00Z"
        nyesteutlopteaktivitet = "2026-03-01T00:00:00Z"
        siste_endringer = mapOf(
            "MAL" to Endring(
                aktivtetId = "123",
                tidspunkt = "2026-05-01T10:00:00Z",
                erSett = "false",
            ),
        )
        tiltak = setOf("ARBFORB")
    }

    private fun PortefoljebrukerOpensearchModell.settYtelser(iDag: LocalDate) {
        aap_kelvin = true
        aap_kelvin_rettighetstype = AapRettighetstype.entries.first()
        aap_kelvin_tom_vedtaksdato = iDag.plusDays(30)
        aap_kelvin_maksdato = iDag.plusDays(180)
        aapmaxtiduke = 156
        aapordinerutlopsdato = iDag.plusDays(90)
        aapunntakukerigjen = 12
        dagputlopuke = 20
        enslige_forsorgere_overgangsstonad = EnsligeForsorgereOvergangsstonad(
            "OVERGANGSSTONAD",
            true,
            iDag.plusDays(90),
            iDag.minusYears(2),
        )
        permutlopuke = 10
        tiltakspenger = true
        tiltakspenger_rettighet = TiltakspengerRettighet.TILTAKSPENGER
        tiltakspenger_vedtaksdato_tom = iDag.plusDays(60)
        utlopsdato = "2026-08-01T00:00:00Z"
        ytelse = "DAGPENGER"
        dagpenger = DagpengerForOpensearch(
            harDagpenger = true,
            rettighetstype = DagpengerRettighetstype.DAGPENGER_ARBEIDSSOKER_ORDINAER,
            datoStans = iDag.plusDays(45),
            antallResterendeDager = 100,
        )
        ungdomsprogram = UngdomsprogramForOpensearch(
            fraOgMed = iDag.minusDays(5),
            tilOgMed = iDag.plusDays(30),
            maksdato = iDag.plusDays(180),
            harForlengetPeriode = true,
        )
        uforetrygd = UforetrygdForOpensearch(
            virkningsdato = iDag.minusDays(30),
            uforegrad = 100,
        )
    }

    private fun PortefoljebrukerOpensearchModell.settDialog() {
        venterpasvarfrabruker = "2026-05-10T00:00:00Z"
        venterpasvarfranav = "2026-05-11T00:00:00Z"
    }

    private fun PortefoljebrukerOpensearchModell.settNavAnsatt(naa: LocalDateTime) {
        egen_ansatt = true
        skjermet_til = naa.plusDays(30)
    }

    private fun PortefoljebrukerOpensearchModell.settCv(iDag: LocalDate) {
        cv_eksistere = true
        neste_cv_kan_deles_status = "KAN_DELES"
        neste_svarfrist_stilling_fra_nav = iDag.plusDays(5)
    }

    private fun PortefoljebrukerOpensearchModell.settAnnet(
        fnr: String,
        iDag: LocalDate,
        naa: LocalDateTime,
    ) {
        fargekategori = "FARGEKATEGORI_A"
        fargekategori_enhetId = "0101"
        huskelapp = HuskelappForBruker(
            iDag.plusDays(7),
            "Test",
            iDag,
            "Z123456",
            UUID.randomUUID().toString(),
            "0101",
        )
        tiltakshendelse = Tiltakshendelse(
            UUID.randomUUID(),
            naa,
            "Tiltakshendelse",
            "https://nav.no",
            Tiltakstype.entries.first(),
            Fnr.of(fnr),
        )
        hendelser = mapOf(
            Kategori.entries.first() to Hendelse.HendelseInnhold(
                beskrivelse = "Hendelse",
                dato = ZonedDateTime.now(),
                lenke = URI.create("https://nav.no").toURL(),
                detaljer = "Detaljer",
            ),
        )
        sykmeldt = SykmeldtForOpensearch(
            startdato = iDag.minusDays(10),
            sluttdato = iDag.plusDays(20),
            harArbeidsgiver = true,
        )
        siste_oppfolging = SisteOppfolgingForOpensearch(
            harSisteOppfolging = SisteOppfolging(
                samtalereferat = SisteOppfolgingReferanseForOpensearch("1", "2023-01-01T00:00:00Z"),
                mote = SisteOppfolgingReferanseForOpensearch("2", "2023-01-02T00:00:00Z"),
                dialog = DialogForOpensearch(
                    sisteMeldingVeileder = SisteOppfolgingReferanseForOpensearch("3", "2023-01-03T00:00:00Z"),
                    sisteMeldingBruker = null
                ),
            ),
            nesteMote = SisteOppfolgingReferanseForOpensearch("4", "2023-01-04T00:00:00Z"),
        )
    }

    private fun opprettAktivBruker(fnr: String, fornavn: String, etternavn: String): AktorId {
        val aktorId = AktorId.of(fnr.padStart(13, '1'))
        pdlIdentRepository.upsertIdenter(
            listOf(
                PDLIdent(aktorId.get(), false, PDLIdent.Gruppe.AKTORID),
                PDLIdent(fnr, false, PDLIdent.Gruppe.FOLKEREGISTERIDENT),
            ),
        )
        pdlPersonRepository.upsertPerson(
            Fnr.of(fnr),
            PDLPerson()
                .setFornavn(fornavn)
                .setEtternavn(etternavn)
                .setKjonn(Kjonn.M)
                .setFoedsel(LocalDate.of(1990, 1, 1))
                .setDiskresjonskode("6")
                .setFoedeland("NOR"),
        )
        oppfolgingRepositoryV2.settUnderOppfolging(aktorId, ZonedDateTime.now().minusDays(5), UUID.randomUUID())
        db.update(
            "INSERT INTO OPPFOLGINGSBRUKER_ARENA_V2 (FODSELSNR, NAV_KONTOR) VALUES (?, ?) ON CONFLICT (FODSELSNR) DO UPDATE SET NAV_KONTOR = EXCLUDED.NAV_KONTOR",
            fnr,
            "0101",
        )
        return aktorId
    }
}
