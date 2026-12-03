package no.nav.pto.veilarbportefolje.oppfolgingsbruker;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.types.identer.AktorId;
import no.nav.common.types.identer.Fnr;
import no.nav.pto.veilarbportefolje.domene.NavKontor;
import no.nav.pto.veilarbportefolje.kafka.KafkaCommonNonKeyedConsumerService;
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexer;
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository;
import no.nav.pto.veilarbportefolje.service.BrukerServiceV2;
import no.nav.pto_schema.enums.arena.Hovedmaal;
import no.nav.pto_schema.enums.arena.Kvalifiseringsgruppe;
import no.nav.pto_schema.enums.arena.Rettighetsgruppe;
import no.nav.pto_schema.kafka.json.topic.onprem.EndringPaaOppfoelgingsBrukerV2;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static no.nav.pto.veilarbportefolje.util.SecureLog.secureLog;

/**
 * Håndterer oppfølgingsbrukerdata fra Arena i tabellen OPPFOLGINGSBRUKER_ARENA_V2.
 * <p>
 * Data kommer inn fra Kafka-topic aapen-fo-endringPaaOppfoelgingsBruker-v2 (kun for brukere under oppfølging),
 * og hentes fra veilarbarena ved start av oppfølging. Data brukes ut i opensearch-indeksering via
 * PostgresOpensearchMapperV2 (kvalifiseringsgruppekode og aapordinerutlopsdato for BATT),
 * møteplan og filtervalg for bosted og personopprinnelse per enhet (nav_kontor).
 * <p>
 * Historiske identer: data lagres på fnr-et Arena sender, som kan være et historisk fnr. Det skal kun finnes én rad
 * per person, så ved lagring slettes rader på personens andre fnr-identer, og meldinger med eldre endret_dato enn en
 * eksisterende rad på noen av identene forkastes. Ved lesing må det derfor slås opp på tvers av alle identer.
 * <p>
 * Data slettes for alle fnr-identer når oppfølging avsluttes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OppfolgingsbrukerServiceV2 extends KafkaCommonNonKeyedConsumerService<EndringPaaOppfoelgingsBrukerV2> {
    private final OppfolgingsbrukerRepositoryV3 oppfolgingsbrukerRepositoryV3;
    private final BrukerServiceV2 brukerServiceV2;
    private final OpensearchIndexer opensearchIndexer;
    private final VeilarbarenaClient veilarbarenaClient;
    private final PdlIdentRepository pdlIdentRepository;

    @Override
    public void behandleKafkaMeldingLogikk(EndringPaaOppfoelgingsBrukerV2 kafkaMelding) {
        String fodselsnummer = kafkaMelding.getFodselsnummer();

        if (!pdlIdentRepository.erBrukerUnderOppfolging(fodselsnummer)) {
            log.info("Bruker er ikke under oppfølging, ignorerer melding.");
            secureLog.info("Bruker er ikke under oppfølging, ignorerer endring på bruker med fnr: {}", fodselsnummer);
            return;
        }

        ZonedDateTime iservDato = Optional.ofNullable(kafkaMelding.getIservFraDato())
                .map(dato -> ZonedDateTime.of(dato.atStartOfDay(), ZoneId.systemDefault()))
                .orElse(null);

        OppfolgingsbrukerEntity oppfolgingsbruker = new OppfolgingsbrukerEntity(
                fodselsnummer,
                kafkaMelding.getFormidlingsgruppe().name(),
                iservDato,
                kafkaMelding.getOppfolgingsenhet(),
                Optional.ofNullable(kafkaMelding.getKvalifiseringsgruppe()).map(Kvalifiseringsgruppe::name).orElse(null),
                Optional.ofNullable(kafkaMelding.getRettighetsgruppe()).map(Rettighetsgruppe::name).orElse(null),
                Optional.ofNullable(kafkaMelding.getHovedmaal()).map(Hovedmaal::name).orElse(null),
                kafkaMelding.getSistEndretDato());
        oppfolgingsbrukerRepositoryV3.leggTilEllerEndreOppfolgingsbruker(oppfolgingsbruker, null, null, hentAlleFnrIdenterForBruker(Fnr.of(fodselsnummer)));

        brukerServiceV2.hentAktorId(Fnr.of(fodselsnummer))
                .ifPresent(id -> {
                    secureLog.info("Fikk endring pa oppfolgingsbruker (V2): {}, topic: aapen-fo-endringPaaOppfoelgingsBruker-v2", id);
                    opensearchIndexer.indekser(id);
                });
    }

    public void hentOgLagreOppfolgingsbruker(AktorId aktorId, NavKontor navKontor) {
        Fnr fnr = pdlIdentRepository.hentFnrForAktivBruker(aktorId);

        Optional<OppfolgingsbrukerDTO> oppfolgingsbrukerDTO = veilarbarenaClient.hentOppfolgingsbruker(fnr);

        if (oppfolgingsbrukerDTO.isEmpty()) {
            secureLog.error("Fant ingen oppfølgingsbrukerdata for bruker med fnr: {}.", fnr);
            throw new RuntimeException("Fant ingen oppfølgingsbrukerdata for brukeren.");
        }

        OppfolgingsbrukerEntity oppfolgingsbrukerEntity = new OppfolgingsbrukerEntity(
                oppfolgingsbrukerDTO.get().getFodselsnr(),
                oppfolgingsbrukerDTO.get().getFormidlingsgruppekode(),
                oppfolgingsbrukerDTO.get().getIservFraDato(),
                oppfolgingsbrukerDTO.get().getNavKontor(),
                oppfolgingsbrukerDTO.get().getKvalifiseringsgruppekode(),
                oppfolgingsbrukerDTO.get().getRettighetsgruppekode(),
                oppfolgingsbrukerDTO.get().getHovedmaalkode(),
                oppfolgingsbrukerDTO.get().getSistEndretDato()
        );

        Fnr fnrFraApi = oppfolgingsbrukerEntity.fodselsnr() != null ? Fnr.of(oppfolgingsbrukerEntity.fodselsnr()) : null;
        oppfolgingsbrukerRepositoryV3.leggTilEllerEndreOppfolgingsbruker(oppfolgingsbrukerEntity, navKontor, aktorId, hentAlleFnrIdenterForBruker(fnrFraApi));
        secureLog.info("Oppfolgingsbruker hentet og lagret for aktorId: {} / fnr: {}.", aktorId, fnr);
    }

    public void slettOppfolgingsbruker(AktorId aktorId, Optional<Fnr> maybeFnr) {
        if (maybeFnr.isEmpty()) {
            secureLog.warn("Kunne ikke slette oppfolgingsbruker med Aktør-ID {}. Årsak fødselsnummer-parameter var tom.", aktorId.get());
            return;
        }

        try {
            int raderSlettet = oppfolgingsbrukerRepositoryV3.slettOppfolgingsbruker(hentAlleFnrIdenterForBruker(maybeFnr.get()));
            oppfolgingsbrukerRepositoryV3.slettNavKontor(aktorId);

            if (raderSlettet != 0) {
                log.info("Oppfolgingsbruker slettet.");
                secureLog.info("Oppfolgingsbruker slettet for fnr: {} / Aktør-ID: {}.", maybeFnr.get(), aktorId.get());
            } else {
                log.info("Fant ingen oppfolgingsbruker å slette.");
                secureLog.info("Fant ingen oppfolgingsbruker å slette for fnr: {} / Aktør-ID: {}.", maybeFnr.get(), aktorId.get());
            }
        } catch (Exception e) {
            secureLog.error(
                    String.format("Kunne ikke slette oppfolgingsbruker for fnr: %s / Aktør-ID: %s.", maybeFnr.get(), aktorId.get()),
                    e
            );
            throw new RuntimeException("Kunne ikke slette oppfolgingsbruker");
        }
    }

    private List<Fnr> hentAlleFnrIdenterForBruker(Fnr fnr) {
        if (fnr == null) {
            return List.of();
        }
        Set<String> identer = new LinkedHashSet<>(pdlIdentRepository.hentFnrIdenterForBruker(fnr.get()).identer());
        identer.add(fnr.get());
        return identer.stream().map(Fnr::of).toList();
    }
}



