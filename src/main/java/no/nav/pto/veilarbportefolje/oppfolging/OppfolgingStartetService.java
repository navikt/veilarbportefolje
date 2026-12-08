package no.nav.pto.veilarbportefolje.oppfolging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.types.identer.AktorId;
import no.nav.common.types.identer.EnhetId;
import no.nav.common.types.identer.Fnr;
import no.nav.pto.veilarbportefolje.aap.AapService;
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterService;
import no.nav.pto.veilarbportefolje.client.VeilarbVeilederClient;
import no.nav.pto.veilarbportefolje.dagpenger.DagpengerService;
import no.nav.pto.veilarbportefolje.domene.NavKontor;
import no.nav.pto.veilarbportefolje.ensligforsorger.EnsligeForsorgereService;
import no.nav.pto.veilarbportefolje.fargekategori.FargekategoriService;
import no.nav.pto.veilarbportefolje.huskelapp.HuskelappService;
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata;
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexer;
import no.nav.pto.veilarbportefolje.oppfolging.domene.OppfolgingData;
import no.nav.pto.veilarbportefolje.oppfolging.dto.OppfolgingsKontorEndretDTO;
import no.nav.pto.veilarbportefolje.oppfolging.dto.StartOppfolgingsperiodeDTO;
import no.nav.pto.veilarbportefolje.oppfolgingsbruker.OppfolgingsbrukerRepositoryV3;
import no.nav.pto.veilarbportefolje.oppfolgingsbruker.OppfolgingsbrukerServiceV2;
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.siste14aVedtak.Siste14aVedtakService;
import no.nav.pto.veilarbportefolje.persononinfo.PdlService;
import no.nav.pto.veilarbportefolje.service.BrukerServiceV2;
import no.nav.pto.veilarbportefolje.sykmeldt.SykmeldtService;
import no.nav.pto.veilarbportefolje.tiltakspenger.TiltakspengerService;
import no.nav.pto.veilarbportefolje.uforetrygd.UforetrygdService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static no.nav.pto.veilarbportefolje.util.SecureLog.secureLog;


@Slf4j
@Service
@RequiredArgsConstructor
public class OppfolgingStartetService {
    private final OppfolgingRepositoryV2 oppfolgingRepositoryV2;
    private final SisteOppfolgingsPeriodeRepository sisteOppfolgingsperiodeRepository;
    private final OpensearchIndexer opensearchIndexer;
    private final PdlService pdlService;
    private final Siste14aVedtakService siste14aVedtakService;
    private final OppfolgingsbrukerServiceV2 oppfolgingsbrukerServiceV2;
    private final EnsligeForsorgereService ensligeForsorgereService;
    private final AapService aapService;
    private final TiltakspengerService tiltakspengerService;
    private final DagpengerService dagpengerService;
    private final UforetrygdService uforetrygdService;
    private final SykmeldtService sykmeldtService;
    private final OppfolgingsbrukerRepositoryV3 oppfolgingsbrukerRepositoryV3;
    private final BrukerServiceV2 brukerServiceV2;
    private final VeilarbVeilederClient veilarbVeilederClient;
    private final HuskelappService huskelappService;
    private final FargekategoriService fargekategoriService;
    private final PlatformTransactionManager transactionManager;
    private final ArbeidssoekerregisterService arbeidssoekerregisterService;

    public void behandleOppfolgingStartetEllerKontorEndret(Fnr fnr, AktorId aktorId, ZonedDateTime oppfolgingStartetDate, NavKontor navKontor, UUID oppfolgingsperiodeUuid) {
        Optional<OppfolgingData> oppfolgingsbruker = oppfolgingRepositoryV2.hentOppfolgingData(aktorId);
        if (oppfolgingsbruker.isPresent() && oppfolgingsbruker.get().getOppfolging()) {
            secureLog.info("Endrer kontor for bruker med aktør-ID: " + aktorId);
            Optional<NavKontor> gammeltNavKontor = brukerServiceV2.hentNavKontor(fnr);
            oppfolgingsbrukerRepositoryV3.upsertNavKontor(aktorId, fnr, navKontor);
            oppdaterEnhetVedKontorbytteHuskelappFargekategori(fnr, aktorId, gammeltNavKontor, navKontor);
            opensearchIndexer.indekser(aktorId);
        } else {
            secureLog.info("Starter oppfølging for bruker med aktør-ID: " + aktorId);
            // upsertNavKontor, altså oppdatering av den nye ao_kontor-tabellen kalles dypere ned
            startOppfolging(aktorId, oppfolgingStartetDate, navKontor, oppfolgingsperiodeUuid);
        }
    }

    public void behandleOppfolgingStartetMelding(StartOppfolgingsperiodeDTO oppfolgingDto, KafkaRecordMetadata kafkaMetadata) {
        sisteOppfolgingsperiodeRepository.oppdaterOppfolgingsperiode(oppfolgingDto, kafkaMetadata);
    }

    public void behandleOppfolgingsKontorEndretMelding(OppfolgingsKontorEndretDTO oppfolgingDto, KafkaRecordMetadata kafkaMetadata) {
        sisteOppfolgingsperiodeRepository.oppdaterOppfolgingsKontor(oppfolgingDto, kafkaMetadata);
    }

    private void oppdaterEnhetVedKontorbytteHuskelappFargekategori(Fnr fnr, AktorId aktorId, Optional<NavKontor> gammeltNavKontor, NavKontor nyttNavKontor) {
        try {
            if (gammeltNavKontor.isPresent() && !Objects.equals(gammeltNavKontor.get(), nyttNavKontor)) {
                brukerServiceV2.hentVeilederForBruker(aktorId).ifPresent(veilederForBruker -> {
                    List<String> veiledereMedTilgangTilEnhet = veilarbVeilederClient.hentVeilederePaaEnhetMachineToMachine(
                            EnhetId.of(nyttNavKontor.getValue()));
                    boolean brukerBlirAutomatiskTilordnetVeileder = veiledereMedTilgangTilEnhet.contains(
                            veilederForBruker.getValue());
                    if (brukerBlirAutomatiskTilordnetVeileder) {
                        fargekategoriService.oppdaterEnhetPaaFargekategori(fnr,
                                EnhetId.of(nyttNavKontor.getValue()),
                                veilederForBruker);
                        huskelappService.oppdaterEnhetPaaHuskelapp(fnr,
                                EnhetId.of(nyttNavKontor.getValue()),
                                veilederForBruker);
                    }
                });
            }
        } catch (Exception e) {
            secureLog.error("Kunne ikke oppdatere enhet på huskelapp eller fargekategori ved kontorbytte for bruker: " + fnr,
                    e);
        }
    }

    public void startOppfolging(AktorId aktorId, ZonedDateTime oppfolgingStartetDate, NavKontor navKontor, UUID oppfolgingsperiodeId) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            pdlService.hentOgLagrePdlData(aktorId);
            oppfolgingRepositoryV2.settUnderOppfolging(aktorId, oppfolgingStartetDate, oppfolgingsperiodeId);
            siste14aVedtakService.hentOgLagreSiste14aVedtak(aktorId);
            oppfolgingsbrukerServiceV2.hentOgLagreOppfolgingsbruker(aktorId, navKontor);
            ensligeForsorgereService.hentOgLagreEnsligForsorgerDataFraApi(aktorId);
            aapService.hentOgLagreAapForBrukerVedOppfolgingStart(aktorId);
            tiltakspengerService.hentOgLagreTiltakspengerForBrukerVedOppfolgingStart(aktorId);
            dagpengerService.hentOgLagreDagpengerForBrukerVedOppfolgingStart(aktorId);
            uforetrygdService.hentOgLagreUføretrygdForBrukerVedOppfolgingStart(aktorId);
            sykmeldtService.hentOgLagreSykmeldtperiodeForBrukerVedOppfolgingStart(aktorId);
            arbeidssoekerregisterService.hentOgLagreArbeidssoekerdataVedOppfolgingStart(aktorId);
        });

        opensearchIndexer.indekser(aktorId);

        secureLog.info("Bruker {} har startet oppfølging: {}", aktorId, oppfolgingStartetDate);
    }
}
