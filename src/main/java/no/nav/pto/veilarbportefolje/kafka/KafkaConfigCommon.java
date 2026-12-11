package no.nav.pto.veilarbportefolje.kafka;

import io.getunleash.DefaultUnleash;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import no.nav.arbeid.cv.avro.Melding;
import no.nav.common.kafka.consumer.KafkaConsumerClient;
import no.nav.common.kafka.consumer.feilhandtering.KafkaConsumerRecordProcessor;
import no.nav.common.kafka.consumer.feilhandtering.KafkaConsumerRepository;
import no.nav.common.kafka.consumer.feilhandtering.backoff.LinearBackoffStrategy;
import no.nav.common.kafka.consumer.feilhandtering.util.KafkaConsumerRecordProcessorBuilder;
import no.nav.common.kafka.consumer.util.KafkaConsumerClientBuilder;
import no.nav.common.kafka.consumer.util.deserializer.Deserializers;
import no.nav.common.kafka.spring.PostgresJdbcTemplateConsumerRepository;
import no.nav.paw.arbeidssokerregisteret.api.v1.Periode;
import no.nav.paw.arbeidssokerregisteret.api.v1.Profilering;
import no.nav.paw.arbeidssokerregisteret.api.v4.OpplysningerOmArbeidssoeker;
import no.nav.pto.veilarbportefolje.aktiviteter.AktivitetService;
import no.nav.pto.veilarbportefolje.aktiviteter.dto.KafkaAktivitetMelding;
import no.nav.pto.veilarbportefolje.aktiviteter.dto.TiltakskodeverkDTO;
import no.nav.pto.veilarbportefolje.aktiviteter.v1.TiltaksaktivitetService;
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterOpplysningerOmArbeidssoekerKafkaMeldingService;
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterPeriodeKafkaMeldingService;
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterProfileringKafkaMeldingService;
import no.nav.pto.veilarbportefolje.arenapakafka.aktiviteter.GruppeAktivitetService;
import no.nav.pto.veilarbportefolje.arenapakafka.aktiviteter.UtdanningsAktivitetService;
import no.nav.pto.veilarbportefolje.arenapakafka.arenaDTO.GruppeAktivitetDTO;
import no.nav.pto.veilarbportefolje.arenapakafka.arenaDTO.UtdanningsAktivitetDTO;
import no.nav.pto.veilarbportefolje.arenapakafka.arenaDTO.YtelsesDTO;
import no.nav.pto.veilarbportefolje.arenapakafka.ytelser.TypeKafkaYtelse;
import no.nav.pto.veilarbportefolje.arenapakafka.ytelser.YtelsesService;
import no.nav.pto.veilarbportefolje.cv.CVServiceV2;
import no.nav.pto.veilarbportefolje.dialog.DialogService;
import no.nav.pto.veilarbportefolje.dialog.DialogdataDto;
import no.nav.pto.veilarbportefolje.ensligforsorger.EnsligeForsorgereService;
import no.nav.pto.veilarbportefolje.ensligforsorger.dto.input.VedtakOvergangsstønadArbeidsoppfølging;
import no.nav.pto.veilarbportefolje.hendelsesfilter.HendelseRecordValue;
import no.nav.pto.veilarbportefolje.hendelsesfilter.HendelseService;
import no.nav.pto.veilarbportefolje.kafka.deserializers.AivenAvroDeserializer;
import no.nav.pto.veilarbportefolje.kafka.unleash.KafkaAivenUnleash;
import no.nav.pto.veilarbportefolje.mal.MalEndringKafkaDTO;
import no.nav.pto.veilarbportefolje.mal.MalService;
import no.nav.pto.veilarbportefolje.opensearch.MetricsReporter;
import no.nav.pto.veilarbportefolje.oppfolging.*;
import no.nav.pto.veilarbportefolje.oppfolging.dto.ManuellStatusDTO;
import no.nav.pto.veilarbportefolje.oppfolging.dto.NyForVeilederDTO;
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.SisteDialogMeldingDTO;
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.SisteDialogService;
import no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode.SisteOppfolgingsPeriodeDTO;
import no.nav.pto.veilarbportefolje.oppfolging.dto.VeilederTilordnetDTO;
import no.nav.pto.veilarbportefolje.oppfolgingsbruker.OppfolgingsbrukerServiceV2;
import no.nav.pto.veilarbportefolje.oppfolgingsperiodeEndret.dto.SisteOppfolgingsperiodeV3Dto;
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.siste14aVedtak.Siste14aVedtakKafkaDto;
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.siste14aVedtak.Siste14aVedtakService;
import no.nav.pto.veilarbportefolje.persononinfo.PdlBrukerdataKafkaService;
import no.nav.pto.veilarbportefolje.persononinfo.PdlResponses.PdlDokument;
import no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet.SisteAktivitetService;
import no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet.SisteOppfolgingsAktivitetMelding;
import no.nav.pto.veilarbportefolje.sistelest.SistLestKafkaMelding;
import no.nav.pto.veilarbportefolje.sistelest.SistLestService;
import no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode.SisteOppfolgingsPeriodeService;
import no.nav.pto.veilarbportefolje.skjerming.SkjermedePersonerService;
import no.nav.pto.veilarbportefolje.skjerming.SkjermingDTO;
import no.nav.pto.veilarbportefolje.skjerming.SkjermingStatusService;
import no.nav.pto.veilarbportefolje.sykmeldt.SykmeldtService;
import no.nav.pto.veilarbportefolje.sykmeldt.dto.SykmeldtPersonKafkaDTO;
import no.nav.pto.veilarbportefolje.tiltakshendelse.TiltakshendelseService;
import no.nav.pto.veilarbportefolje.tiltakshendelse.dto.input.KafkaTiltakshendelse;
import no.nav.pto.veilarbportefolje.vedtakstotte.Kafka14aStatusendring;
import no.nav.pto.veilarbportefolje.vedtakstotte.Utkast14aStatusendringService;
import no.nav.pto.veilarbportefolje.ytelserkafka.YtelserKafkaDTO;
import no.nav.pto.veilarbportefolje.ytelserkafka.YtelserKafkaService;
import no.nav.pto_schema.kafka.json.topic.onprem.EndringPaaOppfoelgingsBrukerV2;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

import static no.nav.common.kafka.consumer.util.ConsumerUtils.findConsumerConfigsWithStoreOnFailure;
import static no.nav.common.kafka.util.KafkaPropertiesPreset.aivenDefaultConsumerProperties;
import static no.nav.common.utils.EnvironmentUtils.isDevelopment;
import static no.nav.pto.veilarbportefolje.config.FeatureToggle.*;
import static org.apache.kafka.clients.consumer.ConsumerConfig.AUTO_OFFSET_RESET_CONFIG;

@Configuration
@DependsOn("avroConfig")
public class KafkaConfigCommon {
    public final static String CLIENT_ID_CONFIG = "veilarbportefolje-consumer";
    public final static String CV_CLIENT_ID_CONFIG = "veilarbportefolje-consumer-cv-endret-3";
    public final static String ARBEIDSSOEKER_V3_CLIENT_ID_CONFIG = "veilarbportefolje-consumer-arbeidssoeker-v3";
    public final static String SISTE_OPPFOLGINGS_PERIODE_CLIENT_ID_CONFIG = "veilarbportefolje-consumer-oppfolgingsperiode-0";

    public enum Topic {
        VEDTAK_STATUS_ENDRING_TOPIC("pto.vedtak-14a-statusendring-v1"),
        SISTE_14A_VEDTAK_TOPIC("pto.siste-14a-vedtak-v1"),
        ARBEIDSOPPFOLGING_VEDTAK_TOPIC("teamfamilie.aapen-ensligforsorger-vedtak-arbeidsoppfolging"),

        DIALOG_CONSUMER_TOPIC("dab.endring-paa-dialog-v1"),

        ENDRING_PAA_MANUELL_STATUS("pto.endring-paa-manuell-status-v1"),

        VEILEDER_TILORDNET("pto.veileder-tilordnet-v1"),

        ENDRING_PAA_NY_FOR_VEILEDER("pto.endring-paa-ny-for-veileder-v1"),

        ENDRING_PA_MAL("pto.endring-paa-maal-v1"),

        SIST_LEST("pto.veileder-har-lest-aktivitetsplanen-v1"),

        ENDRING_PAA_OPPFOLGINGSBRUKER("pto.endring-paa-oppfolgingsbruker-v2"),

        CV_ENDRET_V2("teampam.cv-endret-ekstern-v2"),

        SISTE_OPPFOLGINGS_PERIODE_V3("poao.siste-oppfolgingsperiode-v3"),

        // Arbeidssøkerregisteret
        ARBEIDSSOKERPERIODER_TOPIC("paw.arbeidssokerperioder-v1"),

        OPPLYSNINGER_OM_ARBEIDSSOEKER_TOPIC("paw.opplysninger-om-arbeidssoeker-v1"),
        ARBEIDSSOEKER_PROFILERING_TOPIC("paw.arbeidssoker-profilering-v1"),

        AIVEN_AKTIVITER_TOPIC("pto.aktivitet-portefolje-v1"),

        SISTE_AKTIVITET_TOPIC("dab.siste-aktivitet-hendelse-v1"),

        SISTE_DIALOG_TOPIC("dab.siste-dialog-hendelse-v1"),

        UTDANNINGS_AKTIVITET_ARENA_TOPIC("teamarenanais.aapen-arena-utdanningsaktivitetendret-v1-" + requireKafkaTopicPostfix()),

        GRUPPE_AKTIVITET_ARENA_TOPIC("teamarenanais.aapen-arena-gruppeaktivitetendret-v1-" + requireKafkaTopicPostfix()),

        AAP_ARENA_TOPIC("teamarenanais.aapen-arena-aapvedtakendret-v1-" + requireKafkaTopicPostfix()),

        DAGPENGER_ARENA_TOPIC("teamarenanais.aapen-arena-dagpengevedtakendret-v1-" + requireKafkaTopicPostfix()),

        TILTAKSPENGER_ARENA_TOPIC("teamarenanais.aapen-arena-tiltakspengevedtakendret-v1-" + requireKafkaTopicPostfix()),

        NOM_SKJERMING_STATUS("nom.skjermede-personer-status-v1"),

        NOM_SKJERMEDE_PERSONER("nom.skjermede-personer-v1"),

        PDL_BRUKERDATA("pdl.pdl-persondokument-v1"),

        TILTAKSHENDELSE("obo.tiltakshendelse-v1"),

        TILTAKSNAVN_TOPIC("team-mulighetsrommet.siste-tiltakstyper-v3"),

        PORTEFOLJE_HENDELSESFILTER("obo.portefolje-hendelsesfilter-v1"),

        YTELSER_TOPIC("obo.ytelser-v1"),

        SYKMELDT_TOPIC("teamsykefravr.isoppfolgingstilfelle-oppfolgingstilfelle-person");

        final String topicName;

        Topic(String topicName) {
            this.topicName = topicName;
        }

        public String getTopicName() {
            return this.topicName;
        }
    }

    private final List<KafkaConsumerClient> consumerClientAiven;
    private final KafkaConsumerClient consumerClientAivenSiste14a; // Midlertidig adskilt for egen toggle
    private final KafkaConsumerClient consumerClientAivenCv; // Midlertidig adskilt for egen toggle
    private final KafkaConsumerClient consumerClientAivenArbeidssoekerPeriodeV3;
    private final KafkaConsumerClient consumerClientAivenArbeidssoekerOpplysningerV3;
    private final KafkaConsumerClient consumerClientAivenArbeidssoekerProfileringV3;
    private final KafkaConsumerRecordProcessor consumerRecordProcessor;
    private final KafkaConsumerClient ConsumerClientOppfolgingsperiode;

    public KafkaConfigCommon(
            AktivitetService aktivitetService,
            ArbeidssoekerregisterOpplysningerOmArbeidssoekerKafkaMeldingService arbeidssoekerregisterOpplysningerOmArbeidssoekerKafkaMeldingService,
            ArbeidssoekerregisterPeriodeKafkaMeldingService arbeidssoekerregisterPeriodeKafkaMeldingService,
            ArbeidssoekerregisterProfileringKafkaMeldingService arbeidssoekerregisterProfileringKafkaMeldingService,
            CVServiceV2 cvServiceV2,
            DefaultUnleash defaultUnleash,
            DialogService dialogService,
            EnsligeForsorgereService ensligeForsorgereService,
            GruppeAktivitetService gruppeAktivitetService,
            HendelseService hendelseService,
            JdbcTemplate jdbcTemplate,
            MalService malService,
            ManuellStatusService manuellStatusService,
            NyForVeilederService nyForVeilederService,
            OppfolgingPeriodeService oppfolgingPeriodeService,
            SisteOppfolgingsPeriodeService sisteOppfolgingsPeriodeService,
            OppfolgingsbrukerServiceV2 oppfolgingsbrukerServiceV2,
            PdlBrukerdataKafkaService pdlBrukerdataKafkaService,
            SistLestService sistLestService,
            Siste14aVedtakService siste14aVedtakService,
            SkjermedePersonerService skjermedePersonerService,
            SkjermingStatusService skjermingStatusService,
            SykmeldtService sykmeldtService,
            TiltakshendelseService tiltakshendelseService,
            TiltaksaktivitetService tiltaksaktivitetService,
            UtdanningsAktivitetService utdanningsAktivitetService,
            Utkast14aStatusendringService utkast14aStatusendringService,
            VeilederTilordnetService veilederTilordnetService,
            YtelserKafkaService ytelserKafkaService,
            YtelsesService ytelsesService,
            SisteAktivitetService sisteAktivitetService,
            SisteDialogService sisteDialogService
    ) {
        KafkaConsumerRepository consumerRepository = new PostgresJdbcTemplateConsumerRepository(jdbcTemplate);
        MeterRegistry prometheusMeterRegistry = new MetricsReporter.ProtectedPrometheusMeterRegistry();

        List<KafkaConsumerClientBuilder.TopicConfig<?, ?>> topicConfigsAiven =
                List.of(new KafkaConsumerClientBuilder.TopicConfig<String, UtdanningsAktivitetDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.UTDANNINGS_AKTIVITET_ARENA_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(UtdanningsAktivitetDTO.class),
                                        utdanningsAktivitetService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, SisteOppfolgingsAktivitetMelding>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.SISTE_AKTIVITET_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(SisteOppfolgingsAktivitetMelding.class),
                                        sisteAktivitetService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, SisteDialogMeldingDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.SISTE_DIALOG_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(SisteDialogMeldingDTO.class),
                                        sisteDialogService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, SisteDialogMeldingDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.SISTE_DIALOG_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(SisteDialogMeldingDTO.class),
                                        sisteDialogService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, GruppeAktivitetDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.GRUPPE_AKTIVITET_ARENA_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(GruppeAktivitetDTO.class),
                                        gruppeAktivitetService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, YtelsesDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.AAP_ARENA_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(YtelsesDTO.class),
                                        (melding -> {
                                            ytelsesService.behandleKafkaRecord(melding, TypeKafkaYtelse.AAP);
                                        })
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, YtelsesDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.DAGPENGER_ARENA_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(YtelsesDTO.class),
                                        (melding -> {
                                            ytelsesService.behandleKafkaRecord(melding, TypeKafkaYtelse.DAGPENGER);
                                        })
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, YtelsesDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.TILTAKSPENGER_ARENA_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(YtelsesDTO.class),
                                        (melding -> {
                                            ytelsesService.behandleKafkaRecord(melding, TypeKafkaYtelse.TILTAKSPENGER);
                                        })
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, EndringPaaOppfoelgingsBrukerV2>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.ENDRING_PAA_OPPFOLGINGSBRUKER.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(EndringPaaOppfoelgingsBrukerV2.class),
                                        oppfolgingsbrukerServiceV2::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, KafkaAktivitetMelding>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.AIVEN_AKTIVITER_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(KafkaAktivitetMelding.class),
                                        aktivitetService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, Kafka14aStatusendring>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.VEDTAK_STATUS_ENDRING_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(Kafka14aStatusendring.class),
                                        utkast14aStatusendringService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, VeilederTilordnetDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.VEILEDER_TILORDNET.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(VeilederTilordnetDTO.class),
                                        veilederTilordnetService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, ManuellStatusDTO>()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.ENDRING_PAA_MANUELL_STATUS.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(ManuellStatusDTO.class),
                                        manuellStatusService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, NyForVeilederDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.ENDRING_PAA_NY_FOR_VEILEDER.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(NyForVeilederDTO.class),
                                        nyForVeilederService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, MalEndringKafkaDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.ENDRING_PA_MAL.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(MalEndringKafkaDTO.class),
                                        malService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<Long, SisteOppfolgingsperiodeV3Dto>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.SISTE_OPPFOLGINGS_PERIODE_V3.topicName,
                                        Deserializers.longDeserializer(),
                                        Deserializers.jsonDeserializer(SisteOppfolgingsperiodeV3Dto.class),
                                        oppfolgingPeriodeService::behandleKafkaRecordMedLongKey
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, String>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.NOM_SKJERMING_STATUS.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.stringDeserializer(),
                                        skjermingStatusService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, SkjermingDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.NOM_SKJERMEDE_PERSONER.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(SkjermingDTO.class),
                                        skjermedePersonerService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, DialogdataDto>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.DIALOG_CONSUMER_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(DialogdataDto.class),
                                        dialogService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, SistLestKafkaMelding>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.SIST_LEST.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(SistLestKafkaMelding.class),
                                        sistLestService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, PdlDokument>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.PDL_BRUKERDATA.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(PdlDokument.class),
                                        pdlBrukerdataKafkaService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, VedtakOvergangsstønadArbeidsoppfølging>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.ARBEIDSOPPFOLGING_VEDTAK_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(VedtakOvergangsstønadArbeidsoppfølging.class),
                                        ensligeForsorgereService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, KafkaTiltakshendelse>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.TILTAKSHENDELSE.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(KafkaTiltakshendelse.class),
                                        tiltakshendelseService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, TiltakskodeverkDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.TILTAKSNAVN_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(TiltakskodeverkDTO.class),
                                        tiltaksaktivitetService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, YtelserKafkaDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.YTELSER_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(YtelserKafkaDTO.class),
                                        ytelserKafkaService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, SykmeldtPersonKafkaDTO>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.SYKMELDT_TOPIC.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(SykmeldtPersonKafkaDTO.class),
                                        sykmeldtService::behandleKafkaRecord
                                ),
                        new KafkaConsumerClientBuilder.TopicConfig<String, HendelseRecordValue>()
                                .withLogging()
                                .withMetrics(prometheusMeterRegistry)
                                .withStoreOnFailure(consumerRepository)
                                .withConsumerConfig(
                                        Topic.PORTEFOLJE_HENDELSESFILTER.topicName,
                                        Deserializers.stringDeserializer(),
                                        Deserializers.jsonDeserializer(HendelseRecordValue.class),
                                        hendelseService::behandleKafkaRecord
                                )
                );

        KafkaAivenUnleash kafkaAivenUnleash = new KafkaAivenUnleash(defaultUnleash);

        Properties aivenConsumerProperties = aivenDefaultConsumerProperties(CLIENT_ID_CONFIG);
        aivenConsumerProperties.setProperty(AUTO_OFFSET_RESET_CONFIG, "earliest");

        consumerClientAiven = topicConfigsAiven.stream()
                .map(config ->
                        KafkaConsumerClientBuilder.builder()
                                .withProperties(aivenConsumerProperties)
                                .withTopicConfig(config)
                                .withToggle(kafkaAivenUnleash)
                                .build())
                .collect(Collectors.toList());

        KafkaConsumerClientBuilder.TopicConfig<String, Siste14aVedtakKafkaDto> siste14aTopicConfig =
                new KafkaConsumerClientBuilder.TopicConfig<String, Siste14aVedtakKafkaDto>()
                        .withLogging()
                        .withMetrics(prometheusMeterRegistry)
                        .withStoreOnFailure(consumerRepository)
                        .withConsumerConfig(
                                Topic.SISTE_14A_VEDTAK_TOPIC.topicName,
                                Deserializers.stringDeserializer(),
                                Deserializers.jsonDeserializer(Siste14aVedtakKafkaDto.class),
                                siste14aVedtakService::behandleKafkaRecord
                        );

        consumerClientAivenSiste14a = KafkaConsumerClientBuilder.builder()
                .withProperties(aivenDefaultConsumerProperties(CLIENT_ID_CONFIG))
                .withTopicConfig(siste14aTopicConfig)
                .withToggle(() -> defaultUnleash.isEnabled(KAFKA_SISTE_14A_STOP) || kafkaAivenUnleash.get())
                .build();

        KafkaConsumerClientBuilder.TopicConfig<String, Melding> cvTopicConfig =
                new KafkaConsumerClientBuilder.TopicConfig<String, Melding>()
                        .withLogging()
                        .withMetrics(prometheusMeterRegistry)
                        .withStoreOnFailure(consumerRepository)
                        .withConsumerConfig(
                                Topic.CV_ENDRET_V2.topicName,
                                Deserializers.stringDeserializer(),
                                new AivenAvroDeserializer<Melding>().getDeserializer(),
                                cvServiceV2::behandleKafkaRecord
                        );

        consumerClientAivenCv = KafkaConsumerClientBuilder.builder()
                .withProperties(aivenDefaultConsumerProperties(CV_CLIENT_ID_CONFIG))
                .withTopicConfig(cvTopicConfig)
                .withToggle(kafkaAivenUnleash)
                .build();

        Properties aivenArbeidssoekerV3ConsumerProperties = aivenDefaultConsumerProperties(ARBEIDSSOEKER_V3_CLIENT_ID_CONFIG);
        aivenArbeidssoekerV3ConsumerProperties.setProperty(AUTO_OFFSET_RESET_CONFIG, "earliest");

        KafkaConsumerClientBuilder.TopicConfig<Long, Periode> arbeidssoekerPeriodeV3TopicConfig =
                new KafkaConsumerClientBuilder.TopicConfig<Long, Periode>()
                        .withLogging()
                        .withMetrics(prometheusMeterRegistry)
                        .withConsumerConfig(
                                Topic.ARBEIDSSOKERPERIODER_TOPIC.topicName,
                                Deserializers.longDeserializer(),
                                new AivenAvroDeserializer<Periode>().getDeserializer(),
                                arbeidssoekerregisterPeriodeKafkaMeldingService::behandleKafkaRecordMedLongKey
                        );

        consumerClientAivenArbeidssoekerPeriodeV3 = KafkaConsumerClientBuilder.builder()
                .withProperties(aivenArbeidssoekerV3ConsumerProperties)
                .withTopicConfig(arbeidssoekerPeriodeV3TopicConfig)
                .withToggle(() -> !defaultUnleash.isEnabled(KAFKA_ARBEIDSSOEKER_PERIODE_V3_START_KONSUMERING) || kafkaAivenUnleash.get())
                .build();

        KafkaConsumerClientBuilder.TopicConfig<Long, OpplysningerOmArbeidssoeker> arbeidssoekerOpplysningerV3TopicConfig =
                new KafkaConsumerClientBuilder.TopicConfig<Long, OpplysningerOmArbeidssoeker>()
                        .withLogging()
                        .withMetrics(prometheusMeterRegistry)
                        .withConsumerConfig(
                                Topic.OPPLYSNINGER_OM_ARBEIDSSOEKER_TOPIC.topicName,
                                Deserializers.longDeserializer(),
                                new AivenAvroDeserializer<OpplysningerOmArbeidssoeker>().getDeserializer(),
                                arbeidssoekerregisterOpplysningerOmArbeidssoekerKafkaMeldingService::behandleKafkaRecordMedLongKey
                        );

        consumerClientAivenArbeidssoekerOpplysningerV3 = KafkaConsumerClientBuilder.builder()
                .withProperties(aivenArbeidssoekerV3ConsumerProperties)
                .withTopicConfig(arbeidssoekerOpplysningerV3TopicConfig)
                .withToggle(() -> !defaultUnleash.isEnabled(KAFKA_ARBEIDSSOEKER_OPPLYSNINGER_V3_START_KONSUMERING) || kafkaAivenUnleash.get())
                .build();

        KafkaConsumerClientBuilder.TopicConfig<Long, Profilering> arbeidssoekerProfileringV3TopicConfig =
                new KafkaConsumerClientBuilder.TopicConfig<Long, Profilering>()
                        .withLogging()
                        .withMetrics(prometheusMeterRegistry)
                        .withConsumerConfig(
                                Topic.ARBEIDSSOEKER_PROFILERING_TOPIC.topicName,
                                Deserializers.longDeserializer(),
                                new AivenAvroDeserializer<Profilering>().getDeserializer(),
                                arbeidssoekerregisterProfileringKafkaMeldingService::behandleKafkaRecordMedLongKey
                        );

        consumerClientAivenArbeidssoekerProfileringV3 = KafkaConsumerClientBuilder.builder()
                .withProperties(aivenArbeidssoekerV3ConsumerProperties)
                .withTopicConfig(arbeidssoekerProfileringV3TopicConfig)
                .withToggle(() -> !defaultUnleash.isEnabled(KAFKA_ARBEIDSSOEKER_PROFILERING_V3_START_KONSUMERING) || kafkaAivenUnleash.get())
                .build();

        KafkaConsumerClientBuilder.TopicConfig<Long, SisteOppfolgingsPeriodeDTO> sisteOppfolgingsPeriodeTopicConfig =
                new KafkaConsumerClientBuilder.TopicConfig<Long, SisteOppfolgingsPeriodeDTO>()
                        .withLogging()
                        .withMetrics(prometheusMeterRegistry)
                        .withStoreOnFailure(consumerRepository)
                        .withConsumerConfig(
                                Topic.SISTE_OPPFOLGINGS_PERIODE_V3.topicName,
                                Deserializers.longDeserializer(),
                                Deserializers.jsonDeserializer(SisteOppfolgingsPeriodeDTO.class),
                                sisteOppfolgingsPeriodeService::behandleKafkaRecordMedLongKey
                        );

        ConsumerClientOppfolgingsperiode = KafkaConsumerClientBuilder.builder()
                .withProperties(aivenDefaultConsumerProperties(SISTE_OPPFOLGINGS_PERIODE_CLIENT_ID_CONFIG))
                .withTopicConfig(sisteOppfolgingsPeriodeTopicConfig)
                .withToggle(() -> !defaultUnleash.isEnabled(KAFKA_SISTE_OPPFOLGINGS_PERIODE_START_KONSUMERING) || kafkaAivenUnleash.get())
                .build();

        List<KafkaConsumerClientBuilder.TopicConfig<?, ?>> allTopicConfigs = new java.util.ArrayList<>();
        allTopicConfigs.addAll(topicConfigsAiven);
        allTopicConfigs.add(siste14aTopicConfig);
        allTopicConfigs.add(cvTopicConfig);
        allTopicConfigs.add(sisteOppfolgingsPeriodeTopicConfig);

        consumerRecordProcessor = KafkaConsumerRecordProcessorBuilder
                .builder()
                .withLockProvider(new JdbcTemplateLockProvider(jdbcTemplate))
                .withKafkaConsumerRepository(consumerRepository)
                .withConsumerConfigs(findConsumerConfigsWithStoreOnFailure(allTopicConfigs))
                .withBackoffStrategy(new LinearBackoffStrategy(0, 60 * 60, 200))
                .build();
    }


    @PostConstruct
    public void start() {
        consumerRecordProcessor.start();
        consumerClientAiven.forEach(KafkaConsumerClient::start);
        consumerClientAivenSiste14a.start();
        consumerClientAivenCv.start();
        consumerClientAivenArbeidssoekerPeriodeV3.start();
        consumerClientAivenArbeidssoekerOpplysningerV3.start();
        consumerClientAivenArbeidssoekerProfileringV3.start();
        ConsumerClientOppfolgingsperiode.start();
    }


    public static String requireKafkaTopicPostfix() {
        return isDevelopment().orElse(false) ? "q1" : "p";
    }
}
