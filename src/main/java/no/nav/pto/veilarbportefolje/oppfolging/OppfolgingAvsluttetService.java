package no.nav.pto.veilarbportefolje.oppfolging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.types.identer.AktorId;
import no.nav.common.types.identer.Fnr;
import no.nav.pto.veilarbportefolje.aap.AapService;
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterService;
import no.nav.pto.veilarbportefolje.cv.CVServiceV2;
import no.nav.pto.veilarbportefolje.dagpenger.DagpengerService;
import no.nav.pto.veilarbportefolje.ensligforsorger.EnsligeForsorgereService;
import no.nav.pto.veilarbportefolje.fargekategori.FargekategoriService;
import no.nav.pto.veilarbportefolje.huskelapp.HuskelappService;
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexer;
import no.nav.pto.veilarbportefolje.oppfolging.domene.OppfolgingData;
import no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode.SisteOppfolgingsperiodeData;
import no.nav.pto.veilarbportefolje.oppfolgingsbruker.OppfolgingsbrukerServiceV2;
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.siste14aVedtak.Siste14aVedtakService;
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository;
import no.nav.pto.veilarbportefolje.persononinfo.PdlService;
import no.nav.pto.veilarbportefolje.sisteendring.SisteEndringService;
import no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode.SisteOppfolgingsPeriodeRepository;
import no.nav.pto.veilarbportefolje.sykmeldt.SykmeldtService;
import no.nav.pto.veilarbportefolje.tiltakspenger.TiltakspengerService;
import no.nav.pto.veilarbportefolje.uforetrygd.UforetrygdService;
import no.nav.pto.veilarbportefolje.ungdomsprogram.UngdomsprogramService;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static no.nav.pto.veilarbportefolje.util.DateUtils.toZonedDateTime;
import static no.nav.pto.veilarbportefolje.util.SecureLog.secureLog;


@Slf4j
@Service
@RequiredArgsConstructor
public class OppfolgingAvsluttetService {
    private final HuskelappService huskelappService;
    private final OppfolgingRepositoryV2 oppfolgingRepositoryV2;
    private final SisteOppfolgingsPeriodeRepository sisteOppfolgingsPeriodeRepository;
    private final CVServiceV2 cvServiceV2;
    private final PdlService pdlService;
    private final OpensearchIndexer opensearchIndexer;
    private final SisteEndringService sisteEndringService;
    private final Siste14aVedtakService siste14aVedtakService;
    private final EnsligeForsorgereService ensligeForsorgereService;
    private final PdlIdentRepository pdlIdentRepository;
    private final FargekategoriService fargekategoriService;
    private final OppfolgingsbrukerServiceV2 oppfolgingsbrukerServiceV2;
    private final AapService aapService;
    private final TiltakspengerService tiltakspengerService;
    private final DagpengerService dagpengerService;
    private final UngdomsprogramService ungdomsprogramService;
    private final UforetrygdService uforetrygdService;
    private final SykmeldtService sykmeldtService;
    private final ArbeidssoekerregisterService arbeidssoekerregisterService;

    public void avsluttOppfolging(AktorId aktorId, ZonedDateTime avsluttetDato) {
        Optional<OppfolgingData> oppfolgingsbruker = oppfolgingRepositoryV2.hentOppfolgingData(aktorId);

        if (oppfolgingsbruker.isEmpty() || !oppfolgingsbruker.get().getOppfolging()) {
            // Dersom personen ikke er under oppfølging er det ingenting å foreta seg
            secureLog.info("Fikk avslutt melding for Aktør-ID {} men fant ingen oppfølgingdata på personen. Ignorerer melding.", aktorId.get());
            return;
        }

        ZonedDateTime startdatoNåværendeOppfølging = toZonedDateTime(oppfolgingsbruker.get().getStartDato());
        if (avsluttetDato.isBefore(startdatoNåværendeOppfølging)) {
            // Dersom avsluttet dato er før nåværende startdato skal vi ikke prosessere meldingen,
            // da det mest trolig er en "utdatert" melding. Dette kan eksempelvis skje ved replaying av topic
            // hvor det ligger igjen gamle meldinger som ikke har blitt compactet ennå.
            secureLog.info("Fikk avslutt melding for Aktør-ID {} men personen har en nyere startdato i oppfølgingsdata. " +
                    "Sluttdato i mottatt melding: {}, startdato i nåværende oppfølgingsdata: {}. " +
                    "Ignorerer melding.", aktorId.get(), avsluttetDato, startdatoNåværendeOppfølging);
            return;
        }

        Optional<Fnr> maybeFnr = Optional.ofNullable(pdlIdentRepository.hentFnrForAktivBruker(aktorId));

        oppfolgingRepositoryV2.slettOppfolgingData(aktorId);
        huskelappService.sletteAlleHuskelapperPaaBruker(aktorId, maybeFnr);
        sisteEndringService.slettSisteEndringer(aktorId);
        siste14aVedtakService.slettSiste14aVedtak(aktorId.get());
        pdlService.slettPdlData(aktorId);
        ensligeForsorgereService.slettEnsligeForsorgereData(aktorId);
        fargekategoriService.slettFargekategoriPaaBruker(aktorId, maybeFnr);
        oppfolgingsbrukerServiceV2.slettOppfolgingsbruker(aktorId, maybeFnr);
        aapService.slettAapData(aktorId, maybeFnr);
        tiltakspengerService.slettTiltakspengerData(aktorId, maybeFnr);
        dagpengerService.slettDagpengerData(aktorId, maybeFnr);
        ungdomsprogramService.slettUngdomsprogramData(aktorId, maybeFnr);
        uforetrygdService.slettUforetrygdData(aktorId, maybeFnr);
        sykmeldtService.slettSykmeldtData(aktorId, maybeFnr);
        cvServiceV2.slettCvDataVedAvsluttOppfolging(aktorId, maybeFnr);
        arbeidssoekerregisterService.slettArbeidssoekerregisterDataVedAvsluttOppfolging(aktorId, maybeFnr);
        opensearchIndexer.slettDokumenter(List.of(aktorId));
        secureLog.info("Bruker: {} har avsluttet oppfølging og er slettet", aktorId);
    }

    public void behandleAvsluttOppfolgingsperiode(AktorId aktorId, ZonedDateTime avsluttetDato) {
        Optional<SisteOppfolgingsperiodeData> oppfolgingsbruker = sisteOppfolgingsPeriodeRepository.hentOppfolgingData(aktorId);

        if (oppfolgingsbruker.isEmpty()) {
            // Dersom personen ikke er under oppfølging er det ingenting å foreta seg
            secureLog.info("Fikk avslutt melding for Aktør-ID {} men fant ingen oppfølgingdata på personen. Ignorerer melding.", aktorId.get());
            return;
        }

        ZonedDateTime oppfolgingsStartTidspunkt = toZonedDateTime(oppfolgingsbruker.get().getStartDato());
        if (avsluttetDato.isBefore(oppfolgingsStartTidspunkt)) {
            // Dersom avsluttet dato er før nåværende startdato skal vi ikke prosessere meldingen,
            // da det mest trolig er en "utdatert" melding. Dette kan eksempelvis skje ved replaying av topic
            // hvor det ligger igjen gamle meldinger som ikke har blitt compactet ennå.
            secureLog.info("Fikk avslutt melding for Aktør-ID {} men personen har en nyere startdato i kafka_oppfølgingsperiode_melding. " +
                    "Sluttdato i mottatt melding: {}, startdato i nåværende oppfølgingsdata: {}, oppfolgingsperiodeId: {}" +
                    "Ignorerer melding.", aktorId.get(), avsluttetDato, oppfolgingsStartTidspunkt, oppfolgingsbruker.get().getOppfolgingsperiodeId());
            return;
        }
            sisteOppfolgingsPeriodeRepository.slettSisteOppfolgingsPeriode(aktorId);
    }
}
