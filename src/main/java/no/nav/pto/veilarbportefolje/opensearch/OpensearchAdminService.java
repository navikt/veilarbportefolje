package no.nav.pto.veilarbportefolje.opensearch;

import tools.jackson.databind.node.ObjectNode;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.json.JsonUtils;
import no.nav.common.rest.client.RestUtils;
import no.nav.common.types.identer.AktorId;
import no.nav.pto.veilarbportefolje.opensearch.domene.OpensearchClientConfig;
import okhttp3.*;
import org.apache.commons.io.IOUtils;
import org.opensearch.action.admin.indices.alias.IndicesAliasesRequest;
import org.opensearch.action.admin.indices.delete.DeleteIndexRequest;
import org.opensearch.action.get.GetRequest;
import org.opensearch.action.get.GetResponse;
import org.opensearch.action.support.master.AcknowledgedResponse;
import org.opensearch.client.RequestOptions;
import org.opensearch.client.RestHighLevelClient;
import org.opensearch.client.indices.CreateIndexRequest;
import org.opensearch.client.indices.CreateIndexResponse;
import org.opensearch.client.indices.GetMappingsRequest;
import org.opensearch.client.indices.GetMappingsResponse;
import org.opensearch.common.xcontent.XContentType;
import org.opensearch.index.query.BoolQueryBuilder;
import org.opensearch.index.query.QueryBuilders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static no.nav.common.rest.client.RestClient.baseClient;
import static no.nav.common.rest.client.RestUtils.MEDIA_TYPE_JSON;
import static no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS;
import static no.nav.pto.veilarbportefolje.opensearch.OpensearchCountService.createAbsoluteUrl;
import static no.nav.pto.veilarbportefolje.opensearch.OpensearchCountService.getAuthHeaderValue;
import static org.opensearch.action.admin.indices.alias.IndicesAliasesRequest.AliasActions.Type.ADD;
import static org.opensearch.action.admin.indices.alias.IndicesAliasesRequest.AliasActions.Type.REMOVE;

@Slf4j
@Service
public class OpensearchAdminService {
    private static final String SETTINGS_HASH_FELT = "settings_hash";

    private final RestHighLevelClient restHighLevelClient;
    private final OpensearchClientConfig openSearchClientConfig;
    private final OkHttpClient httpClient;

    @Autowired
    public OpensearchAdminService(RestHighLevelClient restHighLevelClient, OpensearchClientConfig openSearchClientConfig) {
        this.restHighLevelClient = restHighLevelClient;
        this.openSearchClientConfig = openSearchClientConfig;

        this.httpClient = baseClient();
    }

    @SneakyThrows
    public String opprettNyIndeks() {
        return opprettNyIndeks(createIndexName());
    }

    @SneakyThrows
    public String opprettNyIndeks(String indeksNavn) {
        String sourceJson = lesSettingsFil();
        ObjectNode source = (ObjectNode) JsonUtils.getMapper().readTree(sourceJson);
        ((ObjectNode) source.get("mappings"))
                .putObject("_meta")
                .put(SETTINGS_HASH_FELT, beregnSettingsHash(sourceJson));

        CreateIndexRequest request = new CreateIndexRequest(indeksNavn)
                .source(JsonUtils.getMapper().writeValueAsString(source), XContentType.JSON);
        CreateIndexResponse response = restHighLevelClient.indices().create(request, RequestOptions.DEFAULT);

        if (!response.isAcknowledged()) {
            log.error("Kunne ikke opprette ny indeks {}", indeksNavn);
            throw new RuntimeException();
        }
        return indeksNavn;
    }

    public String hentGjeldendeSettingsHash() {
        return beregnSettingsHash(lesSettingsFil());
    }

    @SneakyThrows
    public Optional<String> hentSettingsHashForIndeks(String indeksNavn) {
        GetMappingsResponse response = restHighLevelClient.indices()
                .getMapping(new GetMappingsRequest().indices(indeksNavn), RequestOptions.DEFAULT);

        return Optional.ofNullable(response.mappings().get(indeksNavn))
                .map(mapping -> mapping.getSourceAsMap().get("_meta"))
                .filter(Map.class::isInstance)
                .map(meta -> ((Map<?, ?>) meta).get(SETTINGS_HASH_FELT))
                .map(Object::toString);
    }

    private String lesSettingsFil() {
        return Optional.ofNullable(getClass()
                        .getResourceAsStream("/opensearch_settings.json"))
                .map(this::readJsonFromFileStream)
                .orElseThrow();
    }

    @SneakyThrows
    private static String beregnSettingsHash(String sourceJson) {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(sourceJson.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }

    private static String createIndexName() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm");
        String timestamp = LocalDateTime.now().format(formatter);
        return String.format("%s_%s", BRUKERINDEKS_ALIAS, timestamp);
    }

    @SneakyThrows
    public boolean slettIndex(String indexName) {
        DeleteIndexRequest deleteIndexRequest = new DeleteIndexRequest(indexName);
        boolean acknowledged = restHighLevelClient.indices().delete(deleteIndexRequest, RequestOptions.DEFAULT).isAcknowledged();
        if (!acknowledged) {
            log.error("Kunne ikke slette index: {}", indexName);
        } else {
            log.info("Index: {}, er slettet", indexName);
        }
        return acknowledged;
    }

    @SneakyThrows
    public void opprettAliasForIndeks(String indeks) {
        IndicesAliasesRequest.AliasActions addAliasAction = new IndicesAliasesRequest.AliasActions(ADD)
                .index(indeks)
                .alias(BRUKERINDEKS_ALIAS);

        IndicesAliasesRequest request = new IndicesAliasesRequest().addAliasAction(addAliasAction);
        AcknowledgedResponse response = restHighLevelClient.indices().updateAliases(request, RequestOptions.DEFAULT);

        if (!response.isAcknowledged()) {
            log.error("Kunne ikke legge til alias {}", BRUKERINDEKS_ALIAS);
            throw new RuntimeException();
        }
    }

    @SneakyThrows
    public void slettGammeltOgOppdaterNyttAlias(String gammelIndeks, String nyIndeks) {
        IndicesAliasesRequest.AliasActions removeAliasAction = new IndicesAliasesRequest.AliasActions(REMOVE)
                .index(gammelIndeks)
                .alias(BRUKERINDEKS_ALIAS);

        IndicesAliasesRequest.AliasActions addAliasAction = new IndicesAliasesRequest.AliasActions(ADD)
                .index(nyIndeks)
                // Setter writeIndex = null for senere å kunne lage ny index med writeIndex = true
                .writeIndex(null)
                .alias(BRUKERINDEKS_ALIAS);

        IndicesAliasesRequest request = new IndicesAliasesRequest()
                .addAliasAction(removeAliasAction)
                .addAliasAction(addAliasAction);

        AcknowledgedResponse response = restHighLevelClient.indices().updateAliases(request, RequestOptions.DEFAULT);

        if (!response.isAcknowledged()) {
            log.error("Kunne ikke oppdatere alias {}", BRUKERINDEKS_ALIAS);
        }
    }

    @SneakyThrows
    public String hentAliaser() {
        String url = createAbsoluteUrl(openSearchClientConfig) + "_aliases";
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", getAuthHeaderValue(openSearchClientConfig))
                .build();

        return callAndGetBody(request);
    }

    public String hentBrukerIndex() {
        String url = createAbsoluteUrl(openSearchClientConfig) + "_cat/indices/" + BRUKERINDEKS_ALIAS + "/?h=index";
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", getAuthHeaderValue(openSearchClientConfig))
                .build();

        String[] indexerPaAlias = Objects.requireNonNull(callAndGetBody(request)).split("\\r?\\n");
        if (indexerPaAlias.length != 1) {
            throw new IllegalStateException("Feil antall indexer på alias: " + indexerPaAlias.length);
        }
        return indexerPaAlias[0];

    }

    @SneakyThrows
    public String opprettSkjultSkriveIndeksPaAlias() {
        String nyIndex = opprettNyIndeks();

        BoolQueryBuilder hideAllUsers = QueryBuilders.boolQuery().mustNot(QueryBuilders.existsQuery("fnr"));
        IndicesAliasesRequest.AliasActions addAliasAction = new IndicesAliasesRequest.AliasActions(ADD)
                .index(nyIndex)
                .alias(BRUKERINDEKS_ALIAS)
                // Kun en index kan ha writeIndex = true. Forventes at gammel index har writeIndex = null
                .writeIndex(true)
                .filter(hideAllUsers);

        IndicesAliasesRequest request = new IndicesAliasesRequest().addAliasAction(addAliasAction);
        AcknowledgedResponse response = restHighLevelClient.indices().updateAliases(request, RequestOptions.DEFAULT);

        if (!response.isAcknowledged()) {
            log.error("Kunne ikke legge til alias {}", BRUKERINDEKS_ALIAS);
            throw new RuntimeException();
        }

        return nyIndex;
    }

    public GetResponse fetchDocument(AktorId aktoerId, String indexName) throws IOException {
        GetRequest getRequest = new GetRequest();
        getRequest.index(indexName);
        getRequest.id(aktoerId.toString());
        return restHighLevelClient.get(getRequest, RequestOptions.DEFAULT);
    }

    @SneakyThrows
    private String readJsonFromFileStream(InputStream settings) {
        return IOUtils.toString(settings, String.valueOf(StandardCharsets.UTF_8));
    }

    @SneakyThrows
    private String callAndGetBody(Request request) {
        try (Response response = httpClient.newCall(request).execute()) {
            RestUtils.throwIfNotSuccessful(response);
            try (ResponseBody responseBody = response.body()) {
                if (responseBody == null) {
                    return null;
                }
                return responseBody.string();
            }
        }
    }
}
