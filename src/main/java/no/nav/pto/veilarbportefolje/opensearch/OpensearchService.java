package no.nav.pto.veilarbportefolje.opensearch;

import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import no.nav.common.json.JsonUtils;
import no.nav.common.types.identer.EnhetId;
import no.nav.pto.veilarbportefolje.auth.AuthService;
import no.nav.pto.veilarbportefolje.auth.BrukerinnsynTilganger;
import no.nav.pto.veilarbportefolje.client.VeilarbVeilederClient;
import no.nav.pto.veilarbportefolje.domene.*;
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg;
import no.nav.pto.veilarbportefolje.domene.frontendmodell.PortefoljebrukerFrontendModell;
import no.nav.pto.veilarbportefolje.domene.frontendmodell.PortefoljebrukerFrontendModellMapper;
import no.nav.pto.veilarbportefolje.opensearch.domene.*;
import no.nav.pto.veilarbportefolje.opensearch.domene.StatustallResponse.StatustallAggregation.StatustallFilter.StatustallBuckets;
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository;
import no.nav.pto.veilarbportefolje.persononinfo.domene.NorskIdentMedHistorikk;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.TestOnly;
import org.opensearch.action.search.SearchRequest;
import org.opensearch.action.search.SearchResponse;
import org.opensearch.client.RequestOptions;
import org.opensearch.client.RestHighLevelClient;
import org.opensearch.index.query.BoolQueryBuilder;
import org.opensearch.search.builder.SearchSourceBuilder;
import org.springframework.stereotype.Service;

import java.util.*;

import static java.util.Collections.emptyList;
import static java.util.stream.Collectors.toList;
import static no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS;
import static no.nav.pto.veilarbportefolje.postgres.PostgresIdentPrioriteringKt.alleIdenter;
import static org.opensearch.index.query.QueryBuilders.*;

@Service
@RequiredArgsConstructor
public class OpensearchService {
    private static final int HENT_BRUKERE_MED_FNR_BATCH_STORRELSE = 1000;
    private static final String ENHET_ID = DatafeltKeys.Oppfolging.INSTANCE.getENHET_ID();
    private static final String OPPFOLGING = DatafeltKeys.Oppfolging.INSTANCE.getOPPFOLGING();
    private static final String VEILEDER_ID = DatafeltKeys.Oppfolging.INSTANCE.getVEILEDER_ID();
    private static final String FNR_RAW = DatafeltKeys.raw(DatafeltKeys.Personalia.INSTANCE.getFNR());
    private final RestHighLevelClient restHighLevelClient;
    private final VeilarbVeilederClient veilarbVeilederClient;
    private final AuthService authService;
    private final PdlIdentRepository pdlIdentRepository;
    private final OpensearchFilterQueryBuilder filterQueryBuilder = new OpensearchFilterQueryBuilder();
    private final OpensearchSortQueryBuilder sortQueryBuilder = new OpensearchSortQueryBuilder();

    public BrukereMedAntall hentBrukere(
            String enhetId,
            Optional<String> veilederIdent,
            Sorteringsrekkefolge sorteringsrekkefolge,
            Sorteringsfelt sorteringsfelt,
            Filtervalg filtervalg,
            Integer fra,
            Integer antall
    ) {
        Portefoljesok sok = sokEtterBrukere(enhetId, veilederIdent, sorteringsrekkefolge, sorteringsfelt, filtervalg, fra, antall);

        List<PortefoljebrukerFrontendModell> brukere = sok.resultat().brukere().stream()
                .map(bruker -> mapPortefoljebrukerFraOpensearchModellTilFrontendModell(bruker, sok.veiledereMedTilgangTilEnhet(), filtervalg, sok.brukerinnsynTilganger()))
                .collect(toList());
        return new BrukereMedAntall(sok.resultat().antall(), brukere);
    }

    @TestOnly
    OpensearchBrukereMedAntall hentUsensurerteBrukereFraIndeks(
            String enhetId,
            Optional<String> veilederIdent,
            Sorteringsrekkefolge sorteringsrekkefolge,
            Sorteringsfelt sorteringsfelt,
            Filtervalg filtervalg,
            Integer fra,
            Integer antall
    ) {
        return sokEtterBrukere(enhetId, veilederIdent, sorteringsrekkefolge, sorteringsfelt, filtervalg, fra, antall).resultat();
    }

    private Portefoljesok sokEtterBrukere(
            String enhetId,
            Optional<String> veilederIdent,
            Sorteringsrekkefolge sorteringsrekkefolge,
            Sorteringsfelt sorteringsfelt,
            Filtervalg filtervalg,
            Integer fra,
            Integer antall
    ) {
        SearchSourceBuilder searchSourceBuilder = new SearchSourceBuilder();

        int from = Optional.ofNullable(fra).orElse(0);
        int size = Optional.ofNullable(antall).orElse(5000);

        searchSourceBuilder.from(from);
        searchSourceBuilder.size(size);

        BoolQueryBuilder boolQuery = boolQuery();

        boolQuery.must(matchQuery(ENHET_ID, enhetId));
        boolQuery.must(matchQuery(OPPFOLGING, true));

        boolean kallesFraMinOversikt = veilederIdent.isPresent() && StringUtils.isNotBlank(veilederIdent.get());
        if (kallesFraMinOversikt) {
            boolQuery.filter(termQuery(VEILEDER_ID, veilederIdent.get()));
        }

        List<String> veiledereMedTilgangTilEnhet = veilarbVeilederClient.hentVeilederePaaEnhet(EnhetId.of(enhetId));
        BrukerinnsynTilganger brukerinnsynTilganger = authService.hentVeilederBrukerInnsynTilganger();

        if (filtervalg.harAktiveFilter()) {
            filtervalg.getFerdigfilterListe().forEach(
                    filter -> boolQuery.filter(filterQueryBuilder.leggTilFerdigFilter(filter, veiledereMedTilgangTilEnhet))
            );

            filterQueryBuilder.leggTilManuelleFilter(boolQuery, filtervalg);
            filterQueryBuilder.leggTilBarnUnder18AarFilter(boolQuery, filtervalg, brukerinnsynTilganger);
        }

        searchSourceBuilder.query(boolQuery);
        sortQueryBuilder.sorterQueryParametere(sorteringsrekkefolge, sorteringsfelt, searchSourceBuilder, filtervalg, brukerinnsynTilganger);

        OpensearchResponse response = search(searchSourceBuilder, BRUKERINDEKS_ALIAS, OpensearchResponse.class);
        List<PortefoljebrukerOpensearchModell> brukere = response.hits().getHits().stream()
                .map(Hit::get_source)
                .toList();
        var resultat = new OpensearchBrukereMedAntall(response.hits().getTotal().getValue(), brukere);
        return new Portefoljesok(resultat, veiledereMedTilgangTilEnhet, brukerinnsynTilganger);
    }

    private record Portefoljesok(
            OpensearchBrukereMedAntall resultat,
            List<String> veiledereMedTilgangTilEnhet,
            BrukerinnsynTilganger brukerinnsynTilganger
    ) {
    }

    public Statustall hentStatustallForVeilederPortefolje(String veilederId, String enhetId) {
        BoolQueryBuilder veilederOgEnhetQuery = boolQuery()
                .must(termQuery(OPPFOLGING, true))
                .must(termQuery(ENHET_ID, enhetId))
                .must(termQuery(VEILEDER_ID, veilederId));

        SearchSourceBuilder request = filterQueryBuilder.byggStatustallQuery(veilederOgEnhetQuery, emptyList());

        StatustallResponse response = search(request, BRUKERINDEKS_ALIAS, StatustallResponse.class);
        StatustallBuckets buckets = response.getAggregations().getFilters().getBuckets();
        return new Statustall(buckets);
    }

    public Statustall hentStatusTallForEnhetPortefolje(String enhetId) {
        List<String> veilederPaaEnhet = veilarbVeilederClient.hentVeilederePaaEnhet(EnhetId.of(enhetId));

        BoolQueryBuilder enhetQuery = boolQuery()
                .must(termQuery(OPPFOLGING, true))
                .must(termQuery(ENHET_ID, enhetId));

        SearchSourceBuilder request = filterQueryBuilder.byggStatustallQuery(enhetQuery, veilederPaaEnhet);

        StatustallResponse response = search(request, BRUKERINDEKS_ALIAS, StatustallResponse.class);
        StatustallBuckets buckets = response.getAggregations().getFilters().getBuckets();
        return new Statustall(buckets);
    }

    public FacetResults hentPortefoljestorrelser(String enhetId) {
        SearchSourceBuilder request = filterQueryBuilder.byggPortefoljestorrelserQuery(enhetId);
        PortefoljestorrelserResponse response = search(request, BRUKERINDEKS_ALIAS, PortefoljestorrelserResponse.class);
        List<Bucket> buckets = response.getAggregations().getFilter().getSterms().getBuckets();
        return new FacetResults(buckets);
    }

    // henter brukere fra opensearch basert på fnr, men sjekker også på alle fnr for en bruker. Om data finnes på flere identer, prioriteres aktivt fnr.
    public Map<String, PortefoljebrukerOpensearchModell> hentBrukereMedFnr(List<String> fnrListe) {
        List<String> etterspurteFnr = fnrListe.stream().distinct().toList();
        Map<String, List<NorskIdentMedHistorikk>> fnrIdenterPerBruker = pdlIdentRepository.hentFnrIdenterForBrukere(etterspurteFnr);
        Map<String, PortefoljebrukerOpensearchModell> opensearchBrukerPerIdent = hentBrukereFraIndeksMedFnr(alleIdenter(fnrIdenterPerBruker));

        Map<String, PortefoljebrukerOpensearchModell> brukerPerEtterspurtFnr = new LinkedHashMap<>();
        for (String etterspurtFnr : etterspurteFnr) {
            List<NorskIdentMedHistorikk> identer = fnrIdenterPerBruker.getOrDefault(etterspurtFnr, emptyList());
            List<NorskIdentMedHistorikk> identerMedData = identer.stream()
                    .filter(it -> opensearchBrukerPerIdent.containsKey(it.getFnr()))
                    .toList();

            Optional<NorskIdentMedHistorikk> valgtIdent = identerMedData.stream()
                    .filter(it -> !it.getHistorisk())
                    .findFirst()
                    .or(() -> identerMedData.stream().findFirst());

            valgtIdent.ifPresent(ident -> brukerPerEtterspurtFnr.put(etterspurtFnr, opensearchBrukerPerIdent.get(ident.getFnr())));
        }
        return brukerPerEtterspurtFnr;
    }

    private Map<String, PortefoljebrukerOpensearchModell> hentBrukereFraIndeksMedFnr(List<String> fnrListe) {
        Map<String, PortefoljebrukerOpensearchModell> brukerPerFnr = new HashMap<>();
        for (int fra = 0; fra < fnrListe.size(); fra += HENT_BRUKERE_MED_FNR_BATCH_STORRELSE) {
            List<String> batch = fnrListe.subList(fra, Math.min(fra + HENT_BRUKERE_MED_FNR_BATCH_STORRELSE, fnrListe.size()));

            BoolQueryBuilder boolQuery = boolQuery()
                    .filter(termsQuery(FNR_RAW, batch));

            SearchSourceBuilder searchSourceBuilder = new SearchSourceBuilder()
                    .query(boolQuery)
                    .size(batch.size());

            OpensearchResponse response = search(searchSourceBuilder, BRUKERINDEKS_ALIAS, OpensearchResponse.class);
            response.hits().getHits().stream()
                    .map(Hit::get_source)
                    .filter(bruker -> bruker.getFnr() != null)
                    .forEach(bruker -> brukerPerFnr.put(bruker.getFnr(), bruker));
        }
        return brukerPerFnr;
    }

    @SneakyThrows
    public <T> T search(SearchSourceBuilder searchSourceBuilder, String indexAlias, Class<T> clazz) {
        SearchRequest request = new SearchRequest()
                .indices(indexAlias)
                .source(searchSourceBuilder);

        SearchResponse response = restHighLevelClient.search(request, RequestOptions.DEFAULT);
        return JsonUtils.fromJson(response.toString(), clazz);
    }

    private PortefoljebrukerFrontendModell mapPortefoljebrukerFraOpensearchModellTilFrontendModell(
            PortefoljebrukerOpensearchModell brukerOpensearchModell,
            List<String> aktiveVeilederePaEnhet,
            Filtervalg filtervalg,
            BrukerinnsynTilganger brukerinnsynTilganger
    ) {
        return PortefoljebrukerFrontendModellMapper.INSTANCE.toSensurertPortefoljebrukerFrontendModell(
                brukerOpensearchModell,
                erUfordelt(brukerOpensearchModell, aktiveVeilederePaEnhet),
                filtervalg,
                brukerinnsynTilganger
        );
    }


    private boolean erUfordelt(PortefoljebrukerOpensearchModell brukerOpensearchModell, List<String> veiledereMedTilgangTilEnhet) {
        boolean harVeilederPaaSammeEnhet = brukerOpensearchModell.getVeileder_id() != null && veiledereMedTilgangTilEnhet.contains(brukerOpensearchModell.getVeileder_id());
        return !harVeilederPaaSammeEnhet;
    }
}
