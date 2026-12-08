package no.nav.pto.veilarbportefolje.opensearch;

import io.getunleash.DefaultUnleash;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.types.identer.AktorId;
import no.nav.pto.veilarbportefolje.oppfolging.OppfolgingRepositoryV2;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

import static no.nav.pto.veilarbportefolje.config.FeatureToggle.brukAvAliasIndeksering;

/**
 * Hovedindeksering av alle brukere under oppfølging i OpenSearch. Kjøres hver natt fra {@code SchedulConfig}, og kan
 * startes manuelt fra {@code AdminController}.
 *
 * Er {@code opensearch_settings.json} endret siden gjeldende indeks ble opprettet (hash i
 * {@code mappings._meta.settings_hash} avviker fra filen), eller toggle {@code veilarbportefolje.aliasIndeksering} er på,
 * lages en ny indeks som alias flyttes til når den er ferdig indeksert. Ellers oppdateres brukerne i gjeldende indeks.
 *
 * Feiler indeksering på ny indeks, økes metrikken {@code veilarbportefolje_opensearch_ny_indeks_feilet_total}, som det
 * er satt opp alert på.
 */
@Slf4j
@Service
public class HovedIndekserer {
    private final OpensearchIndexer opensearchIndexer;
    private final OpensearchAdminService opensearchAdminService;
    private final OppfolgingRepositoryV2 oppfolgingRepositoryV2;
    private final DefaultUnleash defaultUnleash;
    private final Counter nyIndeksFeiletTeller;

    public HovedIndekserer(OpensearchIndexer opensearchIndexer,
                           OpensearchAdminService opensearchAdminService,
                           OppfolgingRepositoryV2 oppfolgingRepositoryV2,
                           DefaultUnleash defaultUnleash,
                           MeterRegistry meterRegistry) {
        this.opensearchIndexer = opensearchIndexer;
        this.opensearchAdminService = opensearchAdminService;
        this.oppfolgingRepositoryV2 = oppfolgingRepositoryV2;
        this.defaultUnleash = defaultUnleash;
        this.nyIndeksFeiletTeller = Counter.builder("veilarbportefolje.opensearch.ny_indeks.feilet")
                .description("Antall ganger hovedindeksering på ny OpenSearch-indeks har feilet")
                .register(meterRegistry);
    }

    public void hovedIndeksering() {
        log.info("Starter jobb: hovedindeksering");
        List<AktorId> brukereSomMaOppdateres = oppfolgingRepositoryV2.hentAlleGyldigeBrukereUnderOppfolging();

        if (brukAvAliasIndeksering(defaultUnleash) || erOpensearchSettingsEndret()) {
            try {
                aliasBasertHovedIndeksering(brukereSomMaOppdateres);
            } catch (RuntimeException e) {
                nyIndeksFeiletTeller.increment();
                throw e;
            }
        } else {
            opensearchIndexer.oppdaterAlleBrukereIOpensearch(brukereSomMaOppdateres);
        }
    }

    private boolean erOpensearchSettingsEndret() {
        try {
            String gjeldendeIndeks = opensearchAdminService.hentBrukerIndex();
            String gjeldendeIndeksHash = opensearchAdminService.hentSettingsHashForIndeks(gjeldendeIndeks).orElse(null);
            String settingsHashFraFil = opensearchAdminService.hentGjeldendeSettingsHash();

            boolean erEndret = !Objects.equals(gjeldendeIndeksHash, settingsHashFraFil);
            if (erEndret) {
                log.info("Hovedindeksering: OpenSearch settings er endret (indeks {}: {}, fil: {}). Indekserer på ny indeks",
                        gjeldendeIndeks, gjeldendeIndeksHash, settingsHashFraFil);
            }
            return erEndret;
        } catch (Exception e) {
            log.error("Hovedindeksering: Klarte ikke sjekke om OpenSearch settings er endret. Indekserer på gjeldende indeks", e);
            return false;
        }
    }

    public void aliasBasertHovedIndeksering(List<AktorId> brukere) {
        long tidsStempel0 = System.currentTimeMillis();
        log.info("Hovedindeksering: Indekserer {} brukere", brukere.size());

        String gammelIndex = opensearchAdminService.hentBrukerIndex();
        String nyIndex = opensearchAdminService.opprettSkjultSkriveIndeksPaAlias();
        log.info("Hovedindeksering: skaper 'write index': {}", nyIndex);

        boolean success = tryIndekserAlleBrukere(brukere);
        if (success) {
            opensearchAdminService.slettGammeltOgOppdaterNyttAlias(gammelIndex, nyIndex);
            opensearchAdminService.slettIndex(gammelIndex);
            long tid = System.currentTimeMillis() - tidsStempel0;
            log.info("Hovedindeksering: Ferdig på {} ms, indekserte {} brukere", tid, brukere.size());
        } else {
            opensearchAdminService.slettIndex(nyIndex);
            throw new RuntimeException("Hovedindeksering: ble ikke fullført");
        }
    }

    private boolean tryIndekserAlleBrukere(List<AktorId> brukere) {
        try {
            opensearchIndexer.batchIndeksering(brukere);
            return true;
        } catch (Exception e) {
            log.error("Hovedindeksering feilet", e);
            return false;
        }
    }
}
