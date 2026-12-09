package no.nav.pto.veilarbportefolje.oppfolgingsbruker;

import no.nav.common.types.identer.AktorId;
import no.nav.common.types.identer.Fnr;
import no.nav.pto.veilarbportefolje.auth.BrukerinnsynTilganger;
import no.nav.pto.veilarbportefolje.config.ApplicationConfigTest;
import no.nav.pto.veilarbportefolje.domene.NavKontor;
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository;
import no.nav.pto.veilarbportefolje.persononinfo.domene.PDLIdent;
import no.nav.pto.veilarbportefolje.skjerming.SkjermingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static no.nav.pto.veilarbportefolje.util.DateUtils.now;
import static no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId;
import static no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = ApplicationConfigTest.class)
public class OppfolginsbrukerRepositoryV3Test {
    private JdbcTemplate db;
    private OppfolgingsbrukerRepositoryV3 oppfolgingsbrukerRepository;
    private OppfolgingsbrukerTestRepository oppfolgingsbrukerTestRepository;

    private SkjermingRepository skjermingRepository;

    private final Fnr fnr = Fnr.of("01010112345");
    private final AktorId aktorId = AktorId.of("1111111111111");

    @Autowired
    private PdlIdentRepository pdlIdentRepository;

    @Autowired
    public void OppfolginsbrukerRepositoryTestV2(JdbcTemplate db, OppfolgingsbrukerRepositoryV3 oppfolgingsbrukerRepository, OppfolgingsbrukerTestRepository oppfolgingsbrukerTestRepository) {
        this.db = db;
        this.oppfolgingsbrukerRepository = oppfolgingsbrukerRepository;
        this.oppfolgingsbrukerTestRepository = oppfolgingsbrukerTestRepository;
        skjermingRepository = new SkjermingRepository(db);
    }

    @BeforeEach
    public void resetDb() {
        db.execute("truncate oppfolgingsbruker_arena_v2");
        db.update("truncate bruker_identer");
        db.update("truncate nom_skjerming");
        db.update("truncate ao_kontor");
    }

    @Test
    public void skal_ikke_lagre_oppfolgingsbruker_med_eldre_endret_dato() {
        OppfolgingsbrukerEntity msg = new OppfolgingsbrukerEntity(fnr.get(), "TEST", now().minusDays(1),
                "1001", "ORG", "OP", "TES", now());
        OppfolgingsbrukerEntity old_msg = new OppfolgingsbrukerEntity(fnr.get(), "TEST", now().minusDays(1),
                "1002", "ORG", "OP", "TES", now().minusDays(5));
        pdlIdentRepository.upsertIdenter(
                List.of(
                        new PDLIdent(aktorId.get(), false, PDLIdent.Gruppe.AKTORID),
                        new PDLIdent(fnr.get(), false, PDLIdent.Gruppe.FOLKEREGISTERIDENT)
                )
        );

        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(msg, new NavKontor(msg.nav_kontor()), aktorId, List.of(fnr));
        assertThat(oppfolgingsbrukerTestRepository.getOppfolgingsBruker(fnr).get()).isEqualTo(msg);

        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(old_msg, new NavKontor(old_msg.nav_kontor()), aktorId, List.of(fnr));
        assertThat(oppfolgingsbrukerTestRepository.getOppfolgingsBruker(fnr).get()).isNotEqualTo(old_msg);
    }


    @Test
    public void skal_oppdater_oppfolgingsbruker_fra_nyere_dato() {
        OppfolgingsbrukerEntity msg = new OppfolgingsbrukerEntity(fnr.get(), "TEST", now().minusDays(1),
                "1001", "ORG", "OP", "TES", now().minusDays(5));
        OppfolgingsbrukerEntity new_msg = new OppfolgingsbrukerEntity(fnr.get(), "TEST", now().minusDays(1), "1001", "ORG", "OP", "TES", now());
        pdlIdentRepository.upsertIdenter(
                List.of(
                        new PDLIdent(aktorId.get(), false, PDLIdent.Gruppe.AKTORID),
                        new PDLIdent(fnr.get(), false, PDLIdent.Gruppe.FOLKEREGISTERIDENT)
                )
        );

        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(msg, new NavKontor(msg.nav_kontor()), aktorId, List.of(fnr));
        assertThat(oppfolgingsbrukerTestRepository.getOppfolgingsBruker(fnr).get()).isEqualTo(msg);

        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(new_msg, new NavKontor(new_msg.nav_kontor()), aktorId, List.of(fnr));
        assertThat(oppfolgingsbrukerTestRepository.getOppfolgingsBruker(fnr).get()).isEqualTo(new_msg);
    }

    @Test
    public void skal_hente_nav_kontor_for_flere_brukere() {
        AktorId aktorId2 = AktorId.of("2222222222222");
        AktorId utenKontor = AktorId.of("3333333333333");
        oppfolgingsbrukerRepository.upsertNavKontor(aktorId, fnr, NavKontor.of("0321"));
        oppfolgingsbrukerRepository.upsertNavKontor(aktorId2, randomFnr(), NavKontor.of("1234"));

        Map<AktorId, NavKontor> resultat = oppfolgingsbrukerRepository.hentNavKontorForBrukere(Set.of(aktorId, aktorId2, utenKontor));

        assertThat(resultat).isEqualTo(Map.of(aktorId, NavKontor.of("0321"), aktorId2, NavKontor.of("1234")));
        assertThat(oppfolgingsbrukerRepository.hentNavKontorForBrukere(Set.of())).isEqualTo(Map.of());
    }

    @Test
    public void skjerming_sperretAnsatt() {
        String sperretAnsattFnr = randomFnr().get();
        String kontrollFnr = randomFnr().get();
        settSperretAnsatt(sperretAnsattFnr, true);
        settSperretAnsatt(kontrollFnr, false);

        List<String> medTilgang = oppfolgingsbrukerRepository.finnSkjulteBrukere(List.of(sperretAnsattFnr, kontrollFnr), new BrukerinnsynTilganger(
                false, false, true));
        List<String> utenTilgang = oppfolgingsbrukerRepository.finnSkjulteBrukere(List.of(sperretAnsattFnr, kontrollFnr),
                new BrukerinnsynTilganger(false, false, false));
        assertThat(medTilgang.size()).isEqualTo(0);
        assertThat(utenTilgang.size()).isEqualTo(1);
        assertThat(utenTilgang.stream().anyMatch(x -> x.equals(sperretAnsattFnr))).isTrue();
    }

    @Test
    public void skjerming_skal_finne_skjerming_pa_historisk_fnr() {
        String aktivFnr = randomFnr().get();
        String historiskFnr = randomFnr().get();
        pdlIdentRepository.upsertIdenter(
                List.of(
                        new PDLIdent(aktorId.get(), false, PDLIdent.Gruppe.AKTORID),
                        new PDLIdent(aktivFnr, false, PDLIdent.Gruppe.FOLKEREGISTERIDENT),
                        new PDLIdent(historiskFnr, true, PDLIdent.Gruppe.FOLKEREGISTERIDENT)
                )
        );
        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(
                new OppfolgingsbrukerEntity(aktivFnr, null, null, "0000", null, null, null, now()),
                new NavKontor("0000"),
                aktorId,
                List.of(Fnr.of(aktivFnr)));
        skjermingRepository.settSkjerming(Fnr.of(historiskFnr), true);

        List<String> utenTilgang = oppfolgingsbrukerRepository.finnSkjulteBrukere(List.of(aktivFnr),
                new BrukerinnsynTilganger(false, false, false));

        assertThat(utenTilgang).isEqualTo(List.of(aktivFnr));
    }

    @Test
    public void skjerming_skal_prioritere_aktivt_fnr() {
        String aktivFnr = randomFnr().get();
        String historiskFnr = randomFnr().get();
        pdlIdentRepository.upsertIdenter(
                List.of(
                        new PDLIdent(aktorId.get(), false, PDLIdent.Gruppe.AKTORID),
                        new PDLIdent(aktivFnr, false, PDLIdent.Gruppe.FOLKEREGISTERIDENT),
                        new PDLIdent(historiskFnr, true, PDLIdent.Gruppe.FOLKEREGISTERIDENT)
                )
        );
        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(
                new OppfolgingsbrukerEntity(aktivFnr, null, null, "0000", null, null, null, now()),
                new NavKontor("0000"),
                aktorId,
                List.of(Fnr.of(aktivFnr)));
        skjermingRepository.settSkjerming(Fnr.of(aktivFnr), false);
        skjermingRepository.settSkjerming(Fnr.of(historiskFnr), true);

        List<String> utenTilgang = oppfolgingsbrukerRepository.finnSkjulteBrukere(List.of(aktivFnr),
                new BrukerinnsynTilganger(false, false, false));

        assertThat(utenTilgang).isEmpty();
    }

    @Test
    public void skal_slette_rad_paa_historisk_fnr_naar_nyere_melding_lagres_paa_aktivt_fnr() {
        Fnr aktivFnr = randomFnr();
        Fnr historiskFnr = randomFnr();
        lagreIdenterMedHistoriskFnr(aktivFnr, historiskFnr);
        List<Fnr> alleIdenter = List.of(aktivFnr, historiskFnr);

        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(
                new OppfolgingsbrukerEntity(historiskFnr.get(), null, null, "1001", null, null, null, now().minusDays(1)),
                null, aktorId, alleIdenter);
        OppfolgingsbrukerEntity nyMelding = new OppfolgingsbrukerEntity(aktivFnr.get(), null, null, "1002", null, null, null, now());
        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(nyMelding, null, aktorId, alleIdenter);

        assertThat(hentLagredeFnr()).containsExactly(aktivFnr.get());
        assertThat(oppfolgingsbrukerTestRepository.getOppfolgingsBruker(aktivFnr).get()).isEqualTo(nyMelding);
    }

    @Test
    public void skal_ikke_lagre_melding_naar_historisk_fnr_har_nyere_endret_dato() {
        Fnr aktivFnr = randomFnr();
        Fnr historiskFnr = randomFnr();
        lagreIdenterMedHistoriskFnr(aktivFnr, historiskFnr);
        List<Fnr> alleIdenter = List.of(aktivFnr, historiskFnr);

        OppfolgingsbrukerEntity nyesteMelding = new OppfolgingsbrukerEntity(historiskFnr.get(), null, null, "1001", null, null, null, now());
        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(nyesteMelding, null, aktorId, alleIdenter);
        int raderEndret = oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(
                new OppfolgingsbrukerEntity(aktivFnr.get(), null, null, "1002", null, null, null, now().minusDays(1)),
                null, aktorId, alleIdenter);

        assertThat(raderEndret).isZero();
        assertThat(hentLagredeFnr()).containsExactly(historiskFnr.get());
        assertThat(oppfolgingsbrukerTestRepository.getOppfolgingsBruker(aktivFnr).get()).isEqualTo(nyesteMelding);
    }

    @Test
    public void skal_slette_oppfolgingsbruker_paa_alle_identer() {
        Fnr aktivFnr = randomFnr();
        Fnr historiskFnr = randomFnr();
        Fnr annenBruker = randomFnr();
        db.update("INSERT INTO oppfolgingsbruker_arena_v2 (fodselsnr) VALUES (?), (?), (?)",
                aktivFnr.get(), historiskFnr.get(), annenBruker.get());

        int raderSlettet = oppfolgingsbrukerRepository.slettOppfolgingsbruker(List.of(aktivFnr, historiskFnr));

        assertThat(raderSlettet).isEqualTo(2);
        assertThat(hentLagredeFnr()).containsExactly(annenBruker.get());
    }

    private void lagreIdenterMedHistoriskFnr(Fnr aktivFnr, Fnr historiskFnr) {
        pdlIdentRepository.upsertIdenter(
                List.of(
                        new PDLIdent(aktorId.get(), false, PDLIdent.Gruppe.AKTORID),
                        new PDLIdent(aktivFnr.get(), false, PDLIdent.Gruppe.FOLKEREGISTERIDENT),
                        new PDLIdent(historiskFnr.get(), true, PDLIdent.Gruppe.FOLKEREGISTERIDENT)
                )
        );
    }

    private List<String> hentLagredeFnr() {
        return db.queryForList("SELECT fodselsnr FROM oppfolgingsbruker_arena_v2", String.class);
    }

    private void settSperretAnsatt(String fnr, boolean sperret) {
        lagreIdenter(fnr);
        oppfolgingsbrukerRepository.leggTilEllerEndreOppfolgingsbruker(
                new OppfolgingsbrukerEntity(fnr, null, null, "0000", null, null,
                        null,
                        now()),
                new NavKontor("0000"),
                aktorId,
                List.of(Fnr.of(fnr)));
        skjermingRepository.settSkjerming(Fnr.of(fnr), sperret);
    }

    private void lagreIdenter(String fnr) {
        pdlIdentRepository.upsertIdenter(
                List.of(
                        new PDLIdent(randomAktorId().get(), false, PDLIdent.Gruppe.AKTORID),
                        new PDLIdent(fnr, false, PDLIdent.Gruppe.FOLKEREGISTERIDENT)
                )
        );
    }
}
