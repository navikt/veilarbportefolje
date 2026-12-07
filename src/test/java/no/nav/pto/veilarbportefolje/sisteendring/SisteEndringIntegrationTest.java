package no.nav.pto.veilarbportefolje.sisteendring;

import no.nav.common.types.identer.AktorId;
import no.nav.common.types.identer.Fnr;
import no.nav.pto.veilarbportefolje.aktiviteter.AktivitetService;
import no.nav.pto.veilarbportefolje.aktiviteter.AktiviteterRepositoryV2;
import no.nav.pto.veilarbportefolje.aktiviteter.dto.KafkaAktivitetMelding;
import no.nav.pto.veilarbportefolje.domene.*;
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg;
import no.nav.pto.veilarbportefolje.mal.MalEndringKafkaDTO;
import no.nav.pto.veilarbportefolje.mal.MalService;
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexer;
import no.nav.pto.veilarbportefolje.opensearch.OpensearchService;
import no.nav.pto.veilarbportefolje.oppfolgingsbruker.OppfolgingsbrukerRepositoryV3;
import no.nav.pto.veilarbportefolje.service.BrukerServiceV2;
import no.nav.pto.veilarbportefolje.sistelest.SistLestKafkaMelding;
import no.nav.pto.veilarbportefolje.sistelest.SistLestService;
import no.nav.pto.veilarbportefolje.util.DateUtils;
import no.nav.pto.veilarbportefolje.util.EndToEndTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.opensearch.action.get.GetResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import static java.util.Optional.empty;
import static no.nav.pto.veilarbportefolje.domene.FiltervalgDefaultsKt.getFiltervalgDefaults;
import static no.nav.pto.veilarbportefolje.domene.FiltervalgDefaultsKt.getFiltervalgSisteEndringForJavaTester;
import static no.nav.pto.veilarbportefolje.sisteendring.SisteEndringsKategori.*;
import static no.nav.pto.veilarbportefolje.util.OpensearchTestClient.pollOpensearchUntil;
import static no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;

public class SisteEndringIntegrationTest extends EndToEndTest {
    private final MalService malService;
    private final JdbcTemplate jdbcTemplatePostgres;
    private final AktivitetService aktivitetService;
    private final OpensearchService opensearchService;
    private final SistLestService sistLestService;

    private final VeilederId veilederId = VeilederId.of("Z123456");
    private final NavKontor testEnhet = NavKontor.of("0000");
    private final Fnr fodselsnummer1 = Fnr.ofValidFnr("10108000000"); //TESTFAMILIE
    private Long aktivitetVersion = 1L;

    @Autowired
    public SisteEndringIntegrationTest(MalService malService, JdbcTemplate jdbcTemplatePostgres, OpensearchService opensearchService, SisteEndringService sisteEndringService, AktiviteterRepositoryV2 aktiviteterRepositoryV2,
                                       OpensearchIndexer opensearchIndexer) {
        this.jdbcTemplatePostgres = jdbcTemplatePostgres;
        BrukerServiceV2 brukerService = mock(BrukerServiceV2.class);
        Mockito.when(brukerService.hentVeilederForBruker(any())).thenReturn(Optional.of(veilederId));
        this.aktivitetService = new AktivitetService(aktiviteterRepositoryV2, mock(OppfolgingsbrukerRepositoryV3.class), sisteEndringService, opensearchIndexer);
        this.sistLestService = new SistLestService(brukerService, sisteEndringService);
        this.opensearchService = opensearchService;
        this.malService = malService;
    }

    @BeforeEach
    public void resetMock() {
        jdbcTemplatePostgres.execute("truncate table siste_endring");
        jdbcTemplatePostgres.execute("truncate table oppfolging_data");
        jdbcTemplatePostgres.execute("truncate table aktiviteter");
    }

    @Test
    public void sisteendring_populering_mal() {
        final AktorId aktoerId = randomAktorId();
        testDataClient.lagreBrukerUnderOppfolging(aktoerId, fodselsnummer1, testEnhet.getValue(), null);
        populateOpensearch(testEnhet, veilederId, aktoerId.get());
        String endretTid = "2020-05-28T07:47:42.480Z";
        ZonedDateTime endretTidZonedDateTime = ZonedDateTime.parse(endretTid);

        send_mal_melding(aktoerId, endretTidZonedDateTime);

        GetResponse getResponse = opensearchTestClient.fetchDocument(aktoerId);
        assertThat(getResponse.isExists()).isTrue();

        String endring_mal = getValueFromNestedObject(getResponse, MAL);

        assertThat(endring_mal).isNotNull();
        assertThat(endring_mal).isEqualTo(endretTidZonedDateTime.toString());
    }

    @Test
    public void sisteendring_populering_aktiviteter() {
        final AktorId aktoerId = randomAktorId();
        testDataClient.lagreBrukerUnderOppfolging(aktoerId, fodselsnummer1, testEnhet.getValue(), null);
        populateOpensearch(testEnhet, veilederId, aktoerId.get());
        ZonedDateTime endretTidZonedDateTime = ZonedDateTime.parse("2020-05-28T07:47:42.480Z");
        ZonedDateTime endretTidZonedDateTime_NY_IJOBB = ZonedDateTime.parse("2028-05-28T07:47:42.480Z");
        ZonedDateTime endretTidNyZonedDateTime = ZonedDateTime.parse("2020-11-26T10:40:40.000Z");

        send_aktvitet_melding(aktoerId, endretTidZonedDateTime_NY_IJOBB, KafkaAktivitetMelding.EndringsType.OPPRETTET,
                KafkaAktivitetMelding.AktivitetStatus.PLANLAGT,
                KafkaAktivitetMelding.AktivitetTypeData.IJOBB);
        send_aktvitet_melding(aktoerId, endretTidZonedDateTime, KafkaAktivitetMelding.EndringsType.FLYTTET,
                KafkaAktivitetMelding.AktivitetStatus.FULLFORT,
                KafkaAktivitetMelding.AktivitetTypeData.IJOBB);

        GetResponse getResponse = opensearchTestClient.fetchDocument(aktoerId);
        assertThat(getResponse.isExists()).isTrue();

        String endring_fullfort_ijobb = getValueFromNestedObject(getResponse, FULLFORT_IJOBB);
        String endring_ny_ijobb = getValueFromNestedObject(getResponse, NY_IJOBB);

        assertThat(endring_fullfort_ijobb).isEqualTo(endretTidZonedDateTime.toString());

        assertThat(endring_ny_ijobb).isNotNull();
        assertThat(endring_ny_ijobb).isEqualTo(endretTidZonedDateTime_NY_IJOBB.toString());

        send_aktvitet_melding(aktoerId, endretTidNyZonedDateTime, KafkaAktivitetMelding.EndringsType.FLYTTET,
                KafkaAktivitetMelding.AktivitetStatus.FULLFORT,
                KafkaAktivitetMelding.AktivitetTypeData.IJOBB);
        GetResponse getResponse_2 = opensearchTestClient.fetchDocument(aktoerId);
        assertThat(getResponse_2.isExists()).isTrue();

        String endring_fullfort_ijobb_2 = getValueFromNestedObject(getResponse_2, FULLFORT_IJOBB);
        assertThat(endring_fullfort_ijobb_2).isEqualTo(endretTidNyZonedDateTime.toString());
    }

    @Test
    public void sisteendring_filtrering() {
        final AktorId aktoerId = randomAktorId();
        testDataClient.lagreBrukerUnderOppfolging(aktoerId, fodselsnummer1, testEnhet.getValue(), null);
        ZonedDateTime zonedDateTime = ZonedDateTime.parse("2019-05-28T09:47:42.48+02:00");
        ZonedDateTime zonedDateTime_NY_IJOBB = ZonedDateTime.parse("2020-05-28T09:47:42.48+02:00");

        send_aktvitet_melding(aktoerId, zonedDateTime, KafkaAktivitetMelding.EndringsType.FLYTTET,
                KafkaAktivitetMelding.AktivitetStatus.FULLFORT,
                KafkaAktivitetMelding.AktivitetTypeData.IJOBB);
        send_aktvitet_melding(aktoerId, zonedDateTime_NY_IJOBB, KafkaAktivitetMelding.EndringsType.OPPRETTET,
                KafkaAktivitetMelding.AktivitetStatus.PLANLAGT,
                KafkaAktivitetMelding.AktivitetTypeData.IJOBB);

        GetResponse getResponse = opensearchTestClient.fetchDocument(aktoerId);
        assertThat(getResponse.isExists()).isTrue();

        pollOpensearchUntil(() -> {
            final BrukereMedAntall brukereMedAntall = opensearchService.hentBrukere(
                    testEnhet.getValue(),
                    empty(),
                    Sorteringsrekkefolge.STIGENDE,
                    Sorteringsfelt.IKKE_SATT,
                    getFiltervalg(FULLFORT_IJOBB),
                    null,
                    null);
            return brukereMedAntall.getAntall() == 1;
        });
        verifiserAsynkront(2, TimeUnit.SECONDS, () -> {

            var responseBrukere = opensearchService.hentBrukere(
                    testEnhet.getValue(),
                    empty(),
                    Sorteringsrekkefolge.STIGENDE,
                    Sorteringsfelt.IKKE_SATT,
                    getFiltervalg(FULLFORT_IJOBB),
                    null,
                    null);

            assertThat(responseBrukere.getAntall()).isEqualTo(1);
            assertThat(responseBrukere.getBrukere().get(0).getSisteEndringAvBruker().getTidspunkt())
                    .isEqualTo(DateUtils.fromZonedDateTimeToLocalDateOrNull(zonedDateTime));

        });
    }


    @Test
    public void sisteendring_ulestfilter_skalIkkeKrasjeVedNull() {
        final AktorId aktoerId = randomAktorId();
        populateOpensearch(testEnhet, veilederId, aktoerId.toString());
        pollOpensearchUntil(() -> {
            final BrukereMedAntall brukereMedAntall = opensearchService.hentBrukere(
                    testEnhet.getValue(),
                    empty(),
                    Sorteringsrekkefolge.STIGENDE,
                    Sorteringsfelt.IKKE_SATT,
                    getFiltervalgDefaults(),
                    null,
                    null);

            return brukereMedAntall.getAntall() == 1;
        });

        var responseBrukere = opensearchService.hentBrukere(
                testEnhet.getValue(),
                empty(),
                Sorteringsrekkefolge.STIGENDE,
                Sorteringsfelt.IKKE_SATT,
                getFiltervalg(FULLFORT_IJOBB, true),
                null,
                null);

        assertThat(responseBrukere.getAntall()).isEqualTo(0);
    }

    @Test
    public void sisteendring_ulestfilter() {
        final AktorId aktoerId = randomAktorId();
        testDataClient.lagreBrukerUnderOppfolging(aktoerId, fodselsnummer1, testEnhet.getValue(), null);
        ZonedDateTime endretTid_FULLFORT_IJOBB = ZonedDateTime.parse("2019-05-28T09:47:42.48+02:00");
        ZonedDateTime endretTid_NY_IJOBB = ZonedDateTime.parse("2020-05-28T09:47:42.48+02:00");

        ZonedDateTime lestAvVeilederTid = ZonedDateTime.parse("2019-07-28T09:47:42.48+02:00");

        populateOpensearch(testEnhet, veilederId, aktoerId.toString());
        pollOpensearchUntil(() -> {
            final BrukereMedAntall brukereMedAntall = opensearchService.hentBrukere(
                    testEnhet.getValue(),
                    empty(),
                    Sorteringsrekkefolge.STIGENDE,
                    Sorteringsfelt.IKKE_SATT,
                    getFiltervalgDefaults(),
                    null,
                    null);

            return brukereMedAntall.getAntall() == 1;
        });

        send_aktvitet_melding(aktoerId, endretTid_NY_IJOBB,
                KafkaAktivitetMelding.EndringsType.OPPRETTET,
                KafkaAktivitetMelding.AktivitetStatus.PLANLAGT,
                KafkaAktivitetMelding.AktivitetTypeData.IJOBB);
        send_aktvitet_melding(aktoerId, endretTid_FULLFORT_IJOBB,
                KafkaAktivitetMelding.EndringsType.FLYTTET,
                KafkaAktivitetMelding.AktivitetStatus.FULLFORT,
                KafkaAktivitetMelding.AktivitetTypeData.IJOBB);

        pollOpensearchUntil(() -> {
            final BrukereMedAntall brukereMedAntall = opensearchService.hentBrukere(
                    testEnhet.getValue(),
                    empty(),
                    Sorteringsrekkefolge.STIGENDE,
                    Sorteringsfelt.IKKE_SATT,
                    getFiltervalg(NY_IJOBB),
                    null,
                    null);
            return brukereMedAntall.getAntall() == 1;
        });

        send_sett_aktivitetsplan(aktoerId, lestAvVeilederTid);

        pollOpensearchUntil(() -> {
            final BrukereMedAntall brukereMedAntall = opensearchService.hentBrukere(
                    testEnhet.getValue(),
                    empty(),
                    Sorteringsrekkefolge.STIGENDE,
                    Sorteringsfelt.IKKE_SATT,
                    getFiltervalg(FULLFORT_IJOBB, true),
                    null,
                    null);
            return brukereMedAntall.getAntall() == 0;
        });

        var responseBrukere1 = opensearchService.hentBrukere(
                testEnhet.getValue(),
                empty(),
                Sorteringsrekkefolge.STIGENDE,
                Sorteringsfelt.IKKE_SATT,
                getFiltervalg(NY_IJOBB, true),
                null,
                null);

        assertThat(responseBrukere1.getAntall()).isEqualTo(1);

        var responseBrukere2 = opensearchService.hentBrukere(
                testEnhet.getValue(),
                empty(),
                Sorteringsrekkefolge.STIGENDE,
                Sorteringsfelt.IKKE_SATT,
                getFiltervalg(FULLFORT_IJOBB, true),
                null,
                null);

        assertThat(responseBrukere2.getAntall()).isEqualTo(0);
    }

    private void send_aktvitet_melding(AktorId aktoerId, ZonedDateTime endretDato, KafkaAktivitetMelding.EndringsType endringsType,
                                       KafkaAktivitetMelding.AktivitetStatus status, KafkaAktivitetMelding.AktivitetTypeData typeData) {
        KafkaAktivitetMelding melding = new KafkaAktivitetMelding().setAktivitetId(String.valueOf(getRandomPositiveInteger()))
                .setAktorId(aktoerId.get()).setFraDato(ZonedDateTime.now().minusDays(5)).setEndretDato(endretDato)
                .setAktivitetType(typeData).setAktivitetStatus(status).setEndringsType(endringsType).setLagtInnAv(KafkaAktivitetMelding.InnsenderData.BRUKER)
                .setAvtalt(true).setHistorisk(false).setVersion(++aktivitetVersion);
        aktivitetService.behandleKafkaMeldingLogikk(melding);
    }

    private Integer getRandomPositiveInteger() {
        Random random = new Random();
        return random.nextInt();
    }


    private void send_sett_aktivitetsplan(AktorId aktoerId, ZonedDateTime settDato) {
        SistLestKafkaMelding melding = new SistLestKafkaMelding().setAktorId(aktoerId).setHarLestTidspunkt(settDato).setVeilederId(veilederId);
        sistLestService.behandleKafkaMeldingLogikk(melding);
    }

    private void send_mal_melding(AktorId aktoerId, ZonedDateTime endretDato) {
        MalEndringKafkaDTO kafkamelding = new MalEndringKafkaDTO()
                .setAktorId(aktoerId.get())
                .setLagtInnAv(MalEndringKafkaDTO.InnsenderData.BRUKER)
                .setVeilederIdent("Z12345")
                .setEndretTidspunk(endretDato);
        malService.behandleKafkaMeldingLogikk(kafkamelding);
    }

    private static Filtervalg getFiltervalg(SisteEndringsKategori kategori) {
        return getFiltervalg(kategori, false);
    }

    private static Filtervalg getFiltervalg(SisteEndringsKategori kategori, boolean uleste) {
        Filtervalg filtervalg = getFiltervalgSisteEndringForJavaTester(kategori.name());
        if (uleste) {
            return getFiltervalgSisteEndringForJavaTester(kategori.name(), "ULESTE_ENDRINGER");
        }
        return filtervalg;
    }

    private String getValueFromNestedObject(GetResponse respons, SisteEndringsKategori field) {
        assertThat(respons).isNotNull();
        Object nestedObject = respons.getSourceAsMap().get("siste_endringer");
        if (nestedObject instanceof Map) {
            return ((Map<String, Map<String, String>>) nestedObject).get(field.name()).get("tidspunkt");
        }
        return null;
    }
}
