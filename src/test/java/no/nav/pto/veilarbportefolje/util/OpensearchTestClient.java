package no.nav.pto.veilarbportefolje.util;

import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.json.JsonUtils;
import no.nav.common.types.identer.AktorId;
import no.nav.pto.veilarbportefolje.opensearch.OpensearchAdminService;
import no.nav.pto.veilarbportefolje.opensearch.OpensearchCountService;
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell;
import org.json.JSONException;
import org.json.JSONObject;
import org.opensearch.action.admin.indices.refresh.RefreshRequest;
import org.opensearch.action.get.GetResponse;
import org.opensearch.action.index.IndexRequest;
import org.opensearch.client.RequestOptions;
import org.opensearch.client.RestHighLevelClient;
import org.opensearch.common.xcontent.XContentType;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import static java.lang.System.currentTimeMillis;
import static no.nav.common.json.JsonUtils.toJson;
import static no.nav.pto.veilarbportefolje.opensearch.OpensearchConfig.BRUKERINDEKS_ALIAS;
import static org.assertj.core.api.Assertions.assertThat;

@Slf4j
public class OpensearchTestClient {

    private final RestHighLevelClient restHighLevelClient;
    private final OpensearchAdminService opensearchAdminService;
    private final OpensearchCountService opensearchCountService;

    @Autowired
    public OpensearchTestClient(
            RestHighLevelClient restHighLevelClient, 
            OpensearchAdminService opensearchAdminService, 
            OpensearchCountService opensearchCountService 
    ) {
        this.restHighLevelClient = restHighLevelClient;
        this.opensearchAdminService = opensearchAdminService;
        this.opensearchCountService = opensearchCountService;
    }

    public PortefoljebrukerOpensearchModell hentBrukerFraOpensearch(AktorId aktoerId) {
        return getDocument(aktoerId)
                .map(resp -> JsonUtils.fromJson(resp.getSourceAsString(), PortefoljebrukerOpensearchModell.class))
                .orElseThrow();
    }

    @SneakyThrows
    public GetResponse fetchDocument(AktorId aktoerId) {
        return opensearchAdminService.fetchDocument(aktoerId, BRUKERINDEKS_ALIAS);
    }

    public Optional<GetResponse> getDocument(AktorId aktoerId) {
        try {
            return Optional.of(opensearchAdminService.fetchDocument(aktoerId, BRUKERINDEKS_ALIAS));
        } catch (IOException e) {
            e.printStackTrace();
        }
        return Optional.empty();
    }

    @SneakyThrows
    public void createDocument(AktorId aktoerId, String json) {
        IndexRequest indexRequest = new IndexRequest();
        indexRequest.index(BRUKERINDEKS_ALIAS);
        indexRequest.id(aktoerId.toString());
        indexRequest.source(json, XContentType.JSON);
        restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
    }

    @SneakyThrows
    public int countDocuments() {
        return (int) opensearchCountService.getCount();
    }

    @SneakyThrows
    public void refreshIndex() {
        restHighLevelClient.indices().refresh(new RefreshRequest(BRUKERINDEKS_ALIAS), RequestOptions.DEFAULT);
    }

    public void createUserInOpensearch(AktorId aktoerId) throws JSONException {
        String document = new JSONObject()
                .put("aktoer_id", aktoerId.toString())
                .put("oppfolging", true)
                .toString();

        //create document
        IndexRequest indexRequest = new IndexRequest();
        indexRequest.index(BRUKERINDEKS_ALIAS);
        indexRequest.id(aktoerId.toString());
        indexRequest.source(document, XContentType.JSON);

        try {
            restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        final Optional<GetResponse> getResponse = getDocument(aktoerId);

        assertThat(getResponse).isPresent();
        assertThat(getResponse.get()).isNotNull();
    }

    public void createUserInOpensearch(PortefoljebrukerOpensearchModell bruker) {
        //create document
        IndexRequest indexRequest = new IndexRequest();
        indexRequest.index(BRUKERINDEKS_ALIAS);
        indexRequest.id(bruker.getAktoer_id());
        indexRequest.source(toJson(bruker), XContentType.JSON);

        try {
            restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        final AktorId aktoerId = AktorId.of(Objects.requireNonNull(bruker.getAktoer_id()));
        final Optional<GetResponse> getResponse = getDocument(aktoerId);

        assertThat(getResponse).isPresent();
        assertThat(getResponse.get()).isNotNull();
    }

    public static void pollOpensearchUntil(Supplier<Boolean> func) {
        long t0 = currentTimeMillis();

        while (!func.get()) {
            if (timeout(t0)) {
                throw new RuntimeException();
            }
        }
    }

    private static boolean timeout(long t0) {
        return currentTimeMillis() - t0 > 12_000;
    }

}
