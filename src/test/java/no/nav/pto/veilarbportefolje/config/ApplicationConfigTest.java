package no.nav.pto.veilarbportefolje.config;

import io.getunleash.DefaultUnleash;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import no.nav.common.auth.context.AuthContext;
import no.nav.common.auth.context.AuthContextHolder;
import no.nav.common.auth.context.AuthContextHolderThreadLocal;
import no.nav.common.auth.context.UserRole;
import no.nav.common.job.leader_election.LeaderElectionClient;
import no.nav.common.token_client.client.AzureAdMachineToMachineTokenClient;
import no.nav.common.token_client.client.AzureAdOnBehalfOfTokenClient;
import no.nav.common.utils.Credentials;
import no.nav.poao_tilgang.client.Decision;
import no.nav.pto.veilarbportefolje.aap.AapClient;
import no.nav.pto.veilarbportefolje.aap.AapRepository;
import no.nav.pto.veilarbportefolje.aap.AapService;
import no.nav.pto.veilarbportefolje.aktiviteter.AktivitetService;
import no.nav.pto.veilarbportefolje.aktiviteter.AktiviteterRepositoryV2;
import no.nav.pto.veilarbportefolje.aktiviteter.v1.PortefoljeAktivitetKafkaMeldingRepository;
import no.nav.pto.veilarbportefolje.aktiviteter.v1.TiltaksaktivitetRepository;
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterClient;
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterRepository;
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterService;
import no.nav.pto.veilarbportefolje.arenapakafka.aktiviteter.ArenaHendelseRepository;
import no.nav.pto.veilarbportefolje.arenapakafka.aktiviteter.GruppeAktivitetRepositoryV2;
import no.nav.pto.veilarbportefolje.arenapakafka.aktiviteter.UtdanningsAktivitetService;
import no.nav.pto.veilarbportefolje.arenapakafka.ytelser.YtelsesRepositoryV2;
import no.nav.pto.veilarbportefolje.arenapakafka.ytelser.YtelsesService;
import no.nav.pto.veilarbportefolje.arenapakafka.ytelser.YtelsesStatusRepositoryV2;
import no.nav.pto.veilarbportefolje.auth.AuthService;
import no.nav.pto.veilarbportefolje.auth.PoaoTilgangWrapper;
import no.nav.pto.veilarbportefolje.client.AktorClient;
import no.nav.pto.veilarbportefolje.client.VeilarbVeilederClient;
import no.nav.pto.veilarbportefolje.cv.CVRepositoryV2;
import no.nav.pto.veilarbportefolje.cv.CVServiceV2;
import no.nav.pto.veilarbportefolje.dagpenger.DagpengerClient;
import no.nav.pto.veilarbportefolje.dagpenger.DagpengerRepository;
import no.nav.pto.veilarbportefolje.dagpenger.DagpengerService;
import no.nav.pto.veilarbportefolje.dialog.DialogRepositoryV2;
import no.nav.pto.veilarbportefolje.dialog.DialogService;
import no.nav.pto.veilarbportefolje.ensligforsorger.EnsligeForsorgereRepository;
import no.nav.pto.veilarbportefolje.ensligforsorger.EnsligeForsorgereService;
import no.nav.pto.veilarbportefolje.ensligforsorger.client.EnsligForsorgerClient;
import no.nav.pto.veilarbportefolje.fargekategori.FargekategoriRepository;
import no.nav.pto.veilarbportefolje.fargekategori.FargekategoriService;
import no.nav.pto.veilarbportefolje.hendelsesfilter.HendelseRepository;
import no.nav.pto.veilarbportefolje.hendelsesfilter.HendelseService;
import no.nav.pto.veilarbportefolje.huskelapp.HuskelappRepository;
import no.nav.pto.veilarbportefolje.huskelapp.HuskelappService;
import no.nav.pto.veilarbportefolje.kodeverk.KodeverkClient;
import no.nav.pto.veilarbportefolje.kodeverk.KodeverkService;
import no.nav.pto.veilarbportefolje.lagredefilter.minefilter.MineFilterRepository;
import no.nav.pto.veilarbportefolje.lagredefilter.minefilter.MineFilterService;
import no.nav.pto.veilarbportefolje.lagredefilter.veiledergrupper.VeiledergrupperRepository;
import no.nav.pto.veilarbportefolje.lagredefilter.veiledergrupper.VeiledergrupperService;
import no.nav.pto.veilarbportefolje.mal.MalService;
import no.nav.pto.veilarbportefolje.opensearch.*;
import no.nav.pto.veilarbportefolje.opensearch.domene.OpensearchClientConfig;
import no.nav.pto.veilarbportefolje.oppfolging.*;
import no.nav.pto.veilarbportefolje.oppfolgingsbruker.*;
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.gjeldende14aVedtak.Gjeldende14aVedtakService;
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.siste14aVedtak.Siste14aVedtakRepository;
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.siste14aVedtak.Siste14aVedtakService;
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository;
import no.nav.pto.veilarbportefolje.persononinfo.PdlPersonRepository;
import no.nav.pto.veilarbportefolje.persononinfo.PdlPortefoljeClient;
import no.nav.pto.veilarbportefolje.persononinfo.PdlService;
import no.nav.pto.veilarbportefolje.persononinfo.barnUnder18Aar.BarnUnder18AarRepository;
import no.nav.pto.veilarbportefolje.persononinfo.barnUnder18Aar.BarnUnder18AarService;
import no.nav.pto.veilarbportefolje.persononinfo.domene.PDLIdent;
import no.nav.pto.veilarbportefolje.persononinfo.domene.PDLPerson;
import no.nav.pto.veilarbportefolje.persononinfo.domene.PDLPersonBarn;
import no.nav.pto.veilarbportefolje.persononinfo.personopprinelse.PersonOpprinnelseRepository;
import no.nav.pto.veilarbportefolje.persononinfo.personopprinelse.PersonOpprinnelseService;
import no.nav.pto.veilarbportefolje.postgres.*;
import no.nav.pto.veilarbportefolje.service.BrukerServiceV2;
import no.nav.pto.veilarbportefolje.sisteendring.SisteEndringRepositoryV2;
import no.nav.pto.veilarbportefolje.sisteendring.SisteEndringService;
import no.nav.pto.veilarbportefolje.sistelest.SistLestService;
import no.nav.pto.veilarbportefolje.sisteoppfolging.SisteOppfolgingRepository;
import no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet.SisteAktivitetRepository;
import no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet.SisteAktivitetService;
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.SisteDialogRepository;
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.SisteDialogService;
import no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode.SisteOppfolgingsPeriodeRepository;
import no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode.SisteOppfolgingsPeriodeService;
import no.nav.pto.veilarbportefolje.skjerming.SkjermedePersonerService;
import no.nav.pto.veilarbportefolje.skjerming.SkjermingRepository;
import no.nav.pto.veilarbportefolje.sykmeldt.SykmeldtClient;
import no.nav.pto.veilarbportefolje.sykmeldt.SykmeldtRepository;
import no.nav.pto.veilarbportefolje.sykmeldt.SykmeldtService;
import no.nav.pto.veilarbportefolje.tiltakshendelse.TiltakshendelseRepository;
import no.nav.pto.veilarbportefolje.tiltakshendelse.TiltakshendelseService;
import no.nav.pto.veilarbportefolje.tiltakspenger.TiltakspengerClient;
import no.nav.pto.veilarbportefolje.tiltakspenger.TiltakspengerRespository;
import no.nav.pto.veilarbportefolje.tiltakspenger.TiltakspengerService;
import no.nav.pto.veilarbportefolje.uforetrygd.UforetrygdClient;
import no.nav.pto.veilarbportefolje.uforetrygd.UforetrygdRepository;
import no.nav.pto.veilarbportefolje.uforetrygd.UforetrygdService;
import no.nav.pto.veilarbportefolje.ungdomsprogram.UngdomsprogramClient;
import no.nav.pto.veilarbportefolje.ungdomsprogram.UngdomsprogramRepository;
import no.nav.pto.veilarbportefolje.ungdomsprogram.UngdomsprogramService;
import no.nav.pto.veilarbportefolje.util.OpensearchTestClient;
import no.nav.pto.veilarbportefolje.util.SingletonPostgresContainer;
import no.nav.pto.veilarbportefolje.util.TestDataClient;
import no.nav.pto.veilarbportefolje.util.TestDataUtils;
import no.nav.pto.veilarbportefolje.vedtakstotte.Utkast14aStatusRepository;
import no.nav.pto.veilarbportefolje.vedtakstotte.VedtaksstotteClient;
import org.opensearch.client.RestHighLevelClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static no.nav.pto.veilarbportefolje.domene.Kjonn.K;
import static no.nav.pto.veilarbportefolje.opensearch.OpensearchUtils.createClient;
import static no.nav.pto.veilarbportefolje.util.TestDataUtils.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({EnvironmentProperties.class})
@Import({
        Siste14aVedtakRepository.class,
        Siste14aVedtakService.class,
        BrukerServiceV2.class,
        BrukerRepositoryV2.class,
        AktivitetService.class,
        OppfolgingAvsluttetService.class,
        OpensearchService.class,
        OpensearchIndexer.class,
        OpensearchIndexerPaDatafelt.class,
        OpensearchAdminService.class,
        HovedIndekserer.class,
        AktiviteterRepositoryV2.class,
        OppfolgingRepositoryV2.class,
        OppfolgingsbrukerRepositoryV3.class,
        OppfolgingsbrukerServiceV2.class,
        ManuellStatusService.class,
        DialogService.class,
        DialogRepositoryV2.class,
        CVRepositoryV2.class,
        CVServiceV2.class,
        NyForVeilederService.class,
        VeilederTilordnetService.class,
        OppfolgingStartetService.class,
        SisteEndringService.class,
        SisteEndringRepositoryV2.class,
        SistLestService.class,
        MalService.class,
        UtdanningsAktivitetService.class,
        ArenaHendelseRepository.class,
        GruppeAktivitetRepositoryV2.class,
        TiltaksaktivitetRepository.class,
        PortefoljeAktivitetKafkaMeldingRepository.class,
        PostgresOpensearchMapper.class,
        PostgresYtelserMapper.class,
        PostgresOpensearchMapperV2.class,
        AktivitetOpensearchService.class,
        YtelsesService.class,
        YtelsesRepositoryV2.class,
        YtelsesStatusRepositoryV2.class,
        OppfolgingPeriodeService.class,
        SkjermedePersonerService.class,
        SkjermingRepository.class,
        PdlService.class,
        PdlIdentRepository.class,
        PdlPersonRepository.class,
        OpensearchCountService.class,
        KodeverkService.class,
        PersonOpprinnelseService.class,
        PersonOpprinnelseRepository.class,
        EnsligeForsorgereRepository.class,
        EnsligeForsorgereService.class,
        BarnUnder18AarRepository.class,
        BarnUnder18AarService.class,
        AuthService.class,
        HuskelappService.class,
        HuskelappRepository.class,
        FargekategoriService.class,
        FargekategoriRepository.class,
        ArbeidssoekerregisterService.class,
        ArbeidssoekerregisterRepository.class,
        TiltakshendelseRepository.class,
        TiltakshendelseService.class,
        HendelseRepository.class,
        HendelseService.class,
        Gjeldende14aVedtakService.class,
        AapService.class,
        AapRepository.class,
        TiltakspengerRespository.class,
        TiltakspengerService.class,
        DagpengerRepository.class,
        DagpengerService.class,
        UngdomsprogramService.class,
        UngdomsprogramRepository.class,
        UforetrygdService.class,
        UforetrygdRepository.class,
        SykmeldtService.class,
        SykmeldtRepository.class,
        OppfolgingsbrukerTestRepository.class,
        VeiledergrupperService.class,
        VeiledergrupperRepository.class,
        MineFilterService.class,
        MineFilterRepository.class,
        SisteOppfolgingsPeriodeService.class,
        SisteOppfolgingsPeriodeRepository.class,
        SisteAktivitetService.class,
        SisteAktivitetRepository.class,
        SisteDialogService.class,
        SisteDialogRepository.class,
        SisteOppfolgingRepository.class
})
public class ApplicationConfigTest {

    private static final OpenSearchContainer OPENSEARCH_CONTAINER;
    private static final String OPENSEARCH_TEST_PASSWORD = "test";
    private static final String OPENSEARCH_TEST_USERNAME = "opensearch";

    static {
        OPENSEARCH_CONTAINER = new OpenSearchContainer();
        OPENSEARCH_CONTAINER.withStartupTimeout(Duration.of(5, ChronoUnit.MINUTES));
        OPENSEARCH_CONTAINER.start();
    }


    @Bean
    public TestDataClient dbTestClient(JdbcTemplate jdbcTemplatePostgres,
                                       OppfolgingsbrukerRepositoryV3 oppfolgingsbrukerRepository,
                                       OpensearchTestClient opensearchTestClient,
                                       OppfolgingRepositoryV2 oppfolgingRepositoryV2, PdlIdentRepository pdlIdentRepository,
                                       PdlPersonRepository pdlPersonRepository) {
        return new TestDataClient(jdbcTemplatePostgres, oppfolgingsbrukerRepository,
                opensearchTestClient, oppfolgingRepositoryV2,
                pdlIdentRepository, pdlPersonRepository);
    }

    @Bean
    public OpensearchTestClient opensearchTestClient(
            RestHighLevelClient restHighLevelClient,
            OpensearchAdminService opensearchAdminService,
            OpensearchCountService opensearchCountService
    ) {
        return new OpensearchTestClient(restHighLevelClient, opensearchAdminService, opensearchCountService);
    }

    @Bean
    public MeterRegistry meterRegistry() {
        return new SimpleMeterRegistry();
    }

    @Bean
    public VedtaksstotteClient vedtaksstotteClient() {
        return mock(VedtaksstotteClient.class);
    }

    @Bean
    public Credentials serviceUserCredentials() {
        return new Credentials("username", "password");
    }

    @Bean
    public AktorClient aktorClient() {
        return mock(AktorClient.class);
    }

    @Bean
    public DefaultUnleash defaultUnleash() {
        final DefaultUnleash mock = mock(DefaultUnleash.class);
        when(mock.isEnabled(anyString())).thenReturn(true);

        return mock;
    }

    @Bean
    public RestHighLevelClient restHighLevelClient(OpensearchClientConfig opensearchClientConfig) {
        return createClient(opensearchClientConfig);
    }

    @Bean
    public OpensearchClientConfig opensearchClientConfig() {
        return OpensearchClientConfig.builder()
                .username(OPENSEARCH_TEST_USERNAME)
                .password(OPENSEARCH_TEST_PASSWORD)
                .hostname(OPENSEARCH_CONTAINER.getHost())
                .port(OPENSEARCH_CONTAINER.getFirstMappedPort())
                .scheme("http")
                .build();
    }

    @Bean
    public VeilarbVeilederClient veilarbVeilederClient() {
        return mock(VeilarbVeilederClient.class);
    }

    @Bean
    public Utkast14aStatusRepository vedtakStatusRepositoryV2() {
        return mock(Utkast14aStatusRepository.class);
    }

    @Bean
    public DataSource dataSource() {
        return SingletonPostgresContainer.init().createDataSource();
    }

    @Bean
    @Primary
    public JdbcTemplate db(DataSource datasource) {
        return new JdbcTemplate(datasource);
    }

    @Bean("PostgresJdbcReadOnly")
    public JdbcTemplate dbReadOnly(DataSource datasource) {
        return new JdbcTemplate(datasource);
    }

    @Bean(name = "PostgresNamedJdbcReadOnly")
    public NamedParameterJdbcTemplate dbNamedReadOnly(DataSource datasource) {
        return new NamedParameterJdbcTemplate(datasource);
    }

    @Bean
    public PlatformTransactionManager platformTransactionManager(DataSource datasource) {
        return new DataSourceTransactionManager(datasource);
    }

    @Bean
    public AuthContextHolder authContextHolder() {
        AuthContextHolder authContextHolder = AuthContextHolderThreadLocal.instance();
        authContextHolder.setContext(
                new AuthContext(UserRole.INTERN, TestDataUtils.generateJWT(randomVeilederId().getValue(), UUID.randomUUID().toString()))
        );

        return authContextHolder;
    }

    @Bean
    public AzureAdOnBehalfOfTokenClient azureAdOnBehalfOfTokenClient() {
        return mock(AzureAdOnBehalfOfTokenClient.class);
    }

    @Bean
    public PdlPortefoljeClient pdlClient() {
        PdlPortefoljeClient pdlClient = mock(PdlPortefoljeClient.class);
        when(pdlClient.hentIdenterFraPdl(any())).thenReturn(List.of(
                new PDLIdent(randomFnr().get(), false, PDLIdent.Gruppe.FOLKEREGISTERIDENT),
                new PDLIdent(randomAktorId().get(), false, PDLIdent.Gruppe.AKTORID)
        ));
        when(pdlClient.hentBrukerDataFraPdl(any())).thenReturn(
                new PDLPerson().setKjonn(K));
        when(pdlClient.hentBrukerBarnDataFraPdl(any())).thenReturn(
                new PDLPersonBarn().setFodselsdato(LocalDate.of(2014, 12, 11)));
        return pdlClient;
    }

    @Bean
    public KodeverkClient kodeverkClient() {
        return mock(KodeverkClient.class);
    }

    @Bean
    public AzureAdMachineToMachineTokenClient azureAdMachineToMachineTokenClient() {
        return mock(AzureAdMachineToMachineTokenClient.class);
    }

    @Bean
    public PoaoTilgangWrapper poaoTilgangWrapper() {
        PoaoTilgangWrapper poaoTilgangWrapper = mock(PoaoTilgangWrapper.class);
        when(poaoTilgangWrapper.harVeilederTilgangTilModia()).thenReturn(new Decision.Deny("", ""));
        when(poaoTilgangWrapper.harVeilederTilgangTilEnhet(any())).thenReturn(new Decision.Deny("", ""));
        when(poaoTilgangWrapper.harTilgangTilPerson(any())).thenReturn(new Decision.Deny("", ""));
        when(poaoTilgangWrapper.harVeilederTilgangTilKode6()).thenReturn(new Decision.Deny("", ""));
        when(poaoTilgangWrapper.harVeilederTilgangTilKode7()).thenReturn(new Decision.Deny("", ""));
        when(poaoTilgangWrapper.harVeilederTilgangTilEgenAnsatt()).thenReturn(new Decision.Deny("", ""));
        return poaoTilgangWrapper;
    }

    @Bean
    public VeilarbarenaClient veilarbarenaClient() {
        VeilarbarenaClient veilarbarenaClientMock = mock(VeilarbarenaClient.class);
        when(veilarbarenaClientMock.hentOppfolgingsbruker(any())).thenReturn(Optional.of(mock(OppfolgingsbrukerDTO.class)));
        return veilarbarenaClientMock;
    }

    @Bean
    public LeaderElectionClient leaderElectionClient() {
        LeaderElectionClient mockLeaderElectionClient = mock(LeaderElectionClient.class);
        when(mockLeaderElectionClient.isLeader()).thenReturn(true);
        return mockLeaderElectionClient;
    }

    @Bean
    public EnsligForsorgerClient ensligForsorgerClient() {
        return mock(EnsligForsorgerClient.class);
    }

    @Bean
    public AapClient aapClient() {
        return mock(AapClient.class);
    }

    @Bean
    public ArbeidssoekerregisterClient arbeidssoekerregisterClient() {
        return mock(ArbeidssoekerregisterClient.class);
    }

    @Bean
    public TiltakspengerClient tiltakspengerClient() {
        return mock(TiltakspengerClient.class);
    }

    @Bean
    public DagpengerClient dagpengerClient() {
        return mock(DagpengerClient.class);
    }

    @Bean
    public UngdomsprogramClient ungdomsprogramClient() {
        return mock(UngdomsprogramClient.class);
    }

    @Bean
    public UforetrygdClient uforetrygdClient() {
        return mock(UforetrygdClient.class);
    }

    @Bean
    public SykmeldtClient sykmeldtClient() {
        return mock(SykmeldtClient.class);
    }

    @Bean
    public OppfolgingClient oppfolgingClient() {
        return mock(OppfolgingClient.class);
    }

    @Bean
    public OpensearchFilterQueryBuilder opensearchFilterQueryBuilder() {
        return new OpensearchFilterQueryBuilder();
    }

    @Bean
    public OpensearchSortQueryBuilder opensearchSortQueryBuilder() {
        return new OpensearchSortQueryBuilder();
    }
}
