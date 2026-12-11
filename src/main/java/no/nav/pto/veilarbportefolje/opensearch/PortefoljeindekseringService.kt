package no.nav.pto.veilarbportefolje.opensearch

import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.Gauge
import io.micrometer.core.instrument.MeterRegistry
import no.nav.common.json.JsonUtils.toJson
import no.nav.common.types.identer.AktorId
import no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS
import no.nav.pto.veilarbportefolje.postgres.BrukerRepositoryV2
import no.nav.pto.veilarbportefolje.util.SecureLog.secureLog
import org.opensearch.action.bulk.BulkItemResponse
import org.opensearch.action.bulk.BulkRequest
import org.opensearch.action.index.IndexRequest
import org.opensearch.client.RequestOptions
import org.opensearch.client.RestHighLevelClient
import org.opensearch.common.xcontent.XContentType
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

data class Indekseringsresultat(
    val vellykket: Set<AktorId>,
    val feiletDokument: Set<AktorId>,
    val manglerBrukerdata: Set<AktorId> = emptySet(),
)

/**
 * Porteføljeindeksering med statussporing per person og isolert retry-håndtering.
 *
 * Flyt for [indekserAktiveBrukere]:
 * 1. Synkroniserer `PORTEFOLJEINDEKSERING_STATUS` mot aktive personer i `OPPFOLGING_DATA`.
 * 2. Henter bolker med status `UBEHANDLET` (opptil [OpensearchIndexer.BATCH_SIZE_LIMIT]) og markerer dem `UNDER_BEHANDLING`.
 * 3. Bygger [no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell] via [BrukerRepositoryV2]
 *    og [OpensearchIndexer.flettInnNodvendigData], og indekserer i bulk mot OpenSearch.
 * 4. Markerer vellykkede personer som `INDEKSERT` og feilede personer (både OpenSearch-feil og manglende
 *    brukerdata fra [BrukerRepositoryV2]) tilbake til `UBEHANDLET` med økt forsøksteller (opptil
 *    [PortefoljeindekseringStatusRepository.MAKS_FORSOK] = 3 før status settes til `FEILET` og
 *    `status.feilet`-gaugen øker).
 * 5. Avbryter dersom `maksVarighet` (standard 1 time) overskrides og setter gjenværende til `FEILET`.
 */
@Service
class PortefoljeindekseringService(
    private val statusRepository: PortefoljeindekseringStatusRepository,
    private val brukerRepositoryV2: BrukerRepositoryV2,
    private val opensearchIndexer: OpensearchIndexer,
    private val restHighLevelClient: RestHighLevelClient,
    meterRegistry: MeterRegistry,
) {
    private val prosessertTeller = Counter.builder("veilarbportefolje.portefoljeindeksering.prosessert")
        .description("Antall personer prosessert under porteføljeindeksering")
        .register(meterRegistry)

    init {
        Gauge.builder("veilarbportefolje.portefoljeindeksering.status.feilet", statusRepository) {
            it.antallPermanentFeilet().toDouble()
        }
            .description("Antall personer med permanent feilstatus (FEILET) i PORTEFOLJEINDEKSERING_STATUS")
            .register(meterRegistry)
    }

    /**
     * Kjører full porteføljeindeksering av alle aktive personer i `OPPFOLGING_DATA` inntil alt er
     * ferdig behandlet eller [maksVarighet] overskrides.
     *
     * Med [dryRun] = `true` kjøres hele flyten (DB-synk, henting, fletting, JSON-serialisering og
     * oppdatering av `PORTEFOLJEINDEKSERING_STATUS`) uten å skrive til OpenSearch.
     */
    @JvmOverloads
    fun indekserAktiveBrukere(
        maksVarighet: Duration = Duration.ofHours(1),
        dryRun: Boolean = false,
    ) {
        logger.info("Starter jobb: ny porteføljeindeksering (dryRun={}, maksVarighetMinutter={})", dryRun, maksVarighet.toMinutes())
        val startTid = Instant.now()
        statusRepository.synkAktiveBrukere()
        val totaltAntall = statusRepository.antallUbehandlet()
        val prosesseringStartTid = Instant.now()
        var indeksertTilNaa = 0

        while (true) {
            if (Duration.between(startTid, Instant.now()) >= maksVarighet) {
                val antallFeilet = statusRepository.markerGjenvaerendeSomFeilet(IndekseringFeiltype.MAKS_VARIGHET_OVERSKREDET)
                logger.warn(
                    "Porteføljeindeksering avbrutt etter maksVarighetMinutter={}; markerte {} gjenværende personer som FEILET",
                    maksVarighet.toMinutes(),
                    antallFeilet,
                )
                break
            }

            val bolk = statusRepository.hentUbehandletBolk()
            if (bolk.isEmpty()) break

            val resultat = try {
                indekserBolk(bolk, dryRun)
            } catch (e: RuntimeException) {
                logger.warn("Bulk-indeksering feilet for bolk med {} personer, feiltype={}", bolk.size, e::class.simpleName)
                secureLog.warn("Bulk-indeksering feilet for bolk med ${bolk.size} personer", e)
                statusRepository.markerFeilet(bolk, IndekseringFeiltype.OPENSEARCH_BULK_KALL_FEILET)
                continue
            }

            statusRepository.markerIndeksert(resultat.vellykket)
            indeksertTilNaa += resultat.vellykket.size
            prosessertTeller.increment(bolk.size.toDouble())
            val prosent = if (totaltAntall == 0) 100 else (indeksertTilNaa * 100) / totaltAntall
            val tidBruktTilNaa = Duration.between(startTid, Instant.now()).toSeconds().coerceAtLeast(0).seconds
            val estimertTidIgjen = beregnEstimertTidIgjen(prosesseringStartTid, indeksertTilNaa, totaltAntall)
            logger.info(
                "Porteføljeindeksering fremdrift: {}% ({}/{} personer indeksert, tidBrukt={}, estimertTidIgjen={})",
                prosent,
                indeksertTilNaa,
                totaltAntall,
                tidBruktTilNaa,
                estimertTidIgjen,
            )
            statusRepository.markerFeilet(resultat.feiletDokument, IndekseringFeiltype.OPENSEARCH_DOKUMENT_FEILET)
            statusRepository.markerFeilet(resultat.manglerBrukerdata, IndekseringFeiltype.MANGLER_BRUKERDATA)
        }

        val tidBrukt = Duration.between(startTid, Instant.now()).toSeconds().coerceAtLeast(0).seconds
        logger.info(
            "Ferdig med jobb: ny porteføljeindeksering, dryRun={}, tidBrukt={}, permanentFeilet={}",
            dryRun,
            tidBrukt,
            statusRepository.antallPermanentFeilet(),
        )
    }

    /**
     * Beregner estimert gjenstående tid basert på snitthastigheten siden [prosesseringStartTid]
     * (etter innledende DB-synk) og antall gjenstående personer opp mot [totaltAntall].
     *
     * Returnerer `"0s"` når alle er indeksert, `"ukjent"` dersom ingen personer er indeksert ennå,
     * eller formatert varighet (f.eks. `"4m 12s"`).
     */
    private fun beregnEstimertTidIgjen(prosesseringStartTid: Instant, indeksertTilNaa: Int, totaltAntall: Int): String {
        val gjenstaaende = (totaltAntall - indeksertTilNaa).coerceAtLeast(0)
        if (gjenstaaende == 0) return "0s"
        if (indeksertTilNaa <= 0) return "ukjent"
        val bruktMs = Duration.between(prosesseringStartTid, Instant.now()).toMillis().coerceAtLeast(0)
        val estimertIgjenSekunder = (bruktMs * gjenstaaende) / indeksertTilNaa / 1000
        return estimertIgjenSekunder.seconds.toString()
    }

    fun indekserBolk(aktorIder: Set<AktorId>, dryRun: Boolean = false): Indekseringsresultat {
        require(aktorIder.size <= OpensearchIndexer.BATCH_SIZE_LIMIT) {
            "Bolken kan ikke inneholde mer enn ${OpensearchIndexer.BATCH_SIZE_LIMIT} personer"
        }
        if (aktorIder.isEmpty()) return Indekseringsresultat(emptySet(), emptySet())

        val modeller = brukerRepositoryV2.hentPortefoljeBrukereTilOpensearchModell(aktorIder.toList()).orEmpty()
        val funnetAktorIder = modeller.mapNotNull { it.aktoer_id?.let(AktorId::of) }.toSet()
        val manglerBrukerdata = aktorIder - funnetAktorIder
        if (manglerBrukerdata.isNotEmpty()) {
            logger.warn(
                "Mangler OpenSearch-modell fra BrukerRepositoryV2 for {} personer (mangler aktiv ident, fnr eller brukerdata)",
                manglerBrukerdata.size,
            )
            secureLog.warn(
                "Mangler OpenSearch-modell (mangler aktiv ident, fnr eller brukerdata), aktørIder=${manglerBrukerdata.map { it.get() }}",
            )
        }
        if (modeller.isEmpty()) {
            return Indekseringsresultat(emptySet(), emptySet(), manglerBrukerdata)
        }
        opensearchIndexer.flettInnNodvendigData(modeller)

        val aktorPerDokumentId = funnetAktorIder.associateBy { it.get() }
        val bulk = BulkRequest()
        modeller.forEach { modell ->
            bulk.add(
                IndexRequest(BRUKERINDEKS_ALIAS)
                    .id(modell.aktoer_id)
                    .source(toJson(modell), XContentType.JSON),
            )
        }

        if (dryRun) {
            logger.info(
                "Porteføljeindeksering bulk (dryRun): total={}, vellykket={}, manglerBrukerdata={}",
                aktorIder.size,
                funnetAktorIder.size,
                manglerBrukerdata.size,
            )
            return Indekseringsresultat(funnetAktorIder, emptySet(), manglerBrukerdata)
        }

        return try {
            val response = restHighLevelClient.bulk(bulk, RequestOptions.DEFAULT)
            response.items.filter { it.isFailed }.forEach { item ->
                val aktorId = aktorPerDokumentId[item.id] ?: return@forEach
                val feilnavn = item.failure?.cause?.let { it::class.simpleName } ?: "BulkItemFailure"
                logger.warn("Indeksering av dokument feilet i bulk-svar, feiltype={}", feilnavn)
                secureLog.warn("Indeksering feilet for person med aktørId ${aktorId.get()}: ${item.failureMessage}", item.failure?.cause)
            }

            val vellykket = response.items
                .filterNot { it.isFailed }
                .mapNotNull { aktorPerDokumentId[it.id] }
                .toSet()
            val feiletDokument = funnetAktorIder.filterNot { it in vellykket }.toSet()
            logger.info(
                "Porteføljeindeksering bulk: total={}, vellykket={}, feiletDokument={}, manglerBrukerdata={}, tidMs={}",
                aktorIder.size,
                vellykket.size,
                feiletDokument.size,
                manglerBrukerdata.size,
                response.took.millis,
            )
            Indekseringsresultat(vellykket, feiletDokument, manglerBrukerdata)
        } catch (e: IOException) {
            throw RuntimeException("OpenSearch bulk-kall feilet", e)
        }
    }

    private companion object {
        val logger = LoggerFactory.getLogger(PortefoljeindekseringService::class.java)
    }
}

/**
 * Status for en person i statustabellen `PORTEFOLJEINDEKSERING_STATUS`.
 */
enum class IndekseringStatus {
    /** Klar til å hentes i neste bolk (enten ny, nullet ved jobbstart, eller satt tilbake for nytt forsøk). */
    UBEHANDLET,

    /** Plukket opp av en kjørende bolk og under prosessering. */
    UNDER_BEHANDLING,

    /** Vellykket indeksert i OpenSearch for inneværende kjøring. */
    INDEKSERT,

    /** Nådde maks antall forsøk eller ble avbrutt av maks varighet for jobben. */
    FEILET,
}

/**
 * Årsak til at indeksering feilet for en person i `PORTEFOLJEINDEKSERING_STATUS`.
 */
enum class IndekseringFeiltype {
    /** Hele bulk-kallet mot OpenSearch kastet feil (nettverk, timeout eller utilgjengelig OpenSearch). */
    OPENSEARCH_BULK_KALL_FEILET,

    /** Enkelt-dokumentet ble avvist av OpenSearch i bulk-svaret (for eksempel mapping- eller skrivefeil). */
    OPENSEARCH_DOKUMENT_FEILET,

    /**
     * Personen mangler modell fra `BrukerRepositoryV2` (mangler aktiv ident i `AKTIVE_IDENTER`,
     * har `fnr = null` for eksempel ved NPID/Dolly, eller mangler `BRUKER_DATA` i dev).
     */
    MANGLER_BRUKERDATA,

    /** Jobbens makstid (`maksVarighet`) utløp før personen ble ferdig prosessert. */
    MAKS_VARIGHET_OVERSKREDET,
}
