package no.nav.pto.veilarbportefolje.postgres;

import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.types.identer.AktorId;
import no.nav.pto.veilarbportefolje.kodeverk.KodeverkService;
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell;
import no.nav.pto.veilarbportefolje.persononinfo.personopprinelse.Landgruppe;
import no.nav.pto.veilarbportefolje.util.DateUtils;
import no.nav.pto.veilarbportefolje.vedtakstotte.Kafka14aStatusendring;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static no.nav.common.utils.EnvironmentUtils.isDevelopment;
import static no.nav.pto.veilarbportefolje.arenapakafka.ytelser.YtelseUtils.konverterDagerTilUker;
import static no.nav.pto.veilarbportefolje.database.PostgresTable.OPENSEARCHDATA.*;
import static no.nav.pto.veilarbportefolje.util.DateUtils.*;

@Slf4j
@Repository
@RequiredArgsConstructor
public class BrukerRepositoryV2 {
    @Qualifier("PostgresJdbcReadOnly")
    private final JdbcTemplate db;
    private final KodeverkService kodeverkService;

    public List<PortefoljebrukerOpensearchModell> hentPortefoljeBrukereTilOpensearchModell(List<AktorId> aktorIds) {
        List<PortefoljebrukerOpensearchModell> result = new ArrayList<>();
        var params = aktorIds.stream().map(AktorId::get).collect(Collectors.joining(",", "{", "}"));

        String sql = """
                SELECT
                       OPPFOLGING_DATA.AKTOERID                                 as OPPFOLGING_DATA_AKTOERID,
                       OPPFOLGING_DATA.STARTDATO                                as OPPFOLGING_DATA_STARTDATO,
                       OPPFOLGING_DATA.NY_FOR_VEILEDER                          as OPPFOLGING_DATA_NY_FOR_VEILEDER,
                       OPPFOLGING_DATA.VEILEDERID                               as OPPFOLGING_DATA_VEILEDERID,
                       OPPFOLGING_DATA.MANUELL                                  as OPPFOLGING_DATA_MANUELL,
                       OPPFOLGING_DATA.OPPFOLGING                               as OPPFOLGING_DATA_OPPFOLGING,
                       OPPFOLGING_DATA.TILDELT_TIDSPUNKT                        as OPPFOLGING_DATA_TILDELT_TIDSPUNKT,
                       AKTIVE_IDENTER.FNR                                       as AKTIVE_IDENTER_FNR,
                       AO_KONTOR.KONTOR_ID                                      as AO_KONTOR_KONTOR_ID,
                       BRUKER_DATA.FOEDSELSDATO                                 as BRUKER_DATA_FOEDSELSDATO,
                       BRUKER_DATA.FORNAVN                                      as BRUKER_DATA_FORNAVN,
                       BRUKER_DATA.ETTERNAVN                                    as BRUKER_DATA_ETTERNAVN,
                       BRUKER_DATA.MELLOMNAVN                                   as BRUKER_DATA_MELLOMNAVN,
                       BRUKER_DATA.ER_DOED                                      as BRUKER_DATA_ER_DOED,
                       BRUKER_DATA.KJOENN                                       as BRUKER_DATA_KJOENN,
                       BRUKER_DATA.FOEDELAND                                    as BRUKER_DATA_FOEDELAND,
                       BRUKER_DATA.TALESPRAAKTOLK                               as BRUKER_DATA_TALESPRAAKTOLK,
                       BRUKER_DATA.TEGNSPRAAKTOLK                               as BRUKER_DATA_TEGNSPRAAKTOLK,
                       BRUKER_DATA.TOLKBEHOVSISTOPPDATERT                       as BRUKER_DATA_TOLKBEHOVSISTOPPDATERT,
                       BRUKER_DATA.DISKRESJONKODE                               as BRUKER_DATA_DISKRESJONKODE,
                       BRUKER_DATA.SIKKERHETSTILTAK_TYPE                        as BRUKER_DATA_SIKKERHETSTILTAK_TYPE,
                       BRUKER_DATA.SIKKERHETSTILTAK_GYLDIGFRA                   as BRUKER_DATA_SIKKERHETSTILTAK_GYLDIGFRA,
                       BRUKER_DATA.SIKKERHETSTILTAK_GYLDIGTIL                   as BRUKER_DATA_SIKKERHETSTILTAK_GYLDIGTIL,
                       BRUKER_DATA.SIKKERHETSTILTAK_BESKRIVELSE                 as BRUKER_DATA_SIKKERHETSTILTAK_BESKRIVELSE,
                       BRUKER_DATA.BYDELSNUMMER                                 as BRUKER_DATA_BYDELSNUMMER,
                       BRUKER_DATA.KOMMUNENUMMER                                as BRUKER_DATA_KOMMUNENUMMER,
                       BRUKER_DATA.BOSTEDSISTOPPDATERT                          as BRUKER_DATA_BOSTEDSISTOPPDATERT,
                       BRUKER_DATA.UTENLANDSKADRESSE                            as BRUKER_DATA_UTENLANDSKADRESSE,
                       BRUKER_DATA.HARUKJENTBOSTED                              as BRUKER_DATA_HARUKJENTBOSTED,
                       DIALOG.VENTER_PA_BRUKER                                  as DIALOG_VENTER_PA_BRUKER,
                       DIALOG.VENTER_PA_NAV                                     as DIALOG_VENTER_PA_NAV,
                       UTKAST_14A_STATUS.VEDTAKSTATUS                           as UTKAST_14A_STATUS_VEDTAKSTATUS,
                       UTKAST_14A_STATUS.ANSVARLIG_VEILDERNAVN                  as UTKAST_14A_STATUS_ANSVARLIG_VEILDERNAVN,
                       UTKAST_14A_STATUS.ENDRET_TIDSPUNKT                       as UTKAST_14A_STATUS_ENDRET_TIDSPUNKT,
                       YTELSE_STATUS_FOR_BRUKER.YTELSE                          as YTELSE_STATUS_FOR_BRUKER_YTELSE,
                       YTELSE_STATUS_FOR_BRUKER.AAPMAXTIDUKE                    as YTELSE_STATUS_FOR_BRUKER_AAPMAXTIDUKE,
                       YTELSE_STATUS_FOR_BRUKER.AAPUNNTAKDAGERIGJEN             as YTELSE_STATUS_FOR_BRUKER_AAPUNNTAKDAGERIGJEN,
                       YTELSE_STATUS_FOR_BRUKER.DAGPUTLOPUKE                    as YTELSE_STATUS_FOR_BRUKER_DAGPUTLOPUKE,
                       YTELSE_STATUS_FOR_BRUKER.PERMUTLOPUKE                    as YTELSE_STATUS_FOR_BRUKER_PERMUTLOPUKE,
                       YTELSE_STATUS_FOR_BRUKER.UTLOPSDATO                      as YTELSE_STATUS_FOR_BRUKER_UTLOPSDATO
                from OPPFOLGING_DATA
                         inner join AKTIVE_IDENTER                              on OPPFOLGING_DATA.AKTOERID = AKTIVE_IDENTER.AKTORID
                         left join BRUKER_DATA                                  on BRUKER_DATA.FREG_IDENT = AKTIVE_IDENTER.FNR
                         left join DIALOG                                       on DIALOG.AKTOERID = AKTIVE_IDENTER.AKTORID
                         left join UTKAST_14A_STATUS                            on UTKAST_14A_STATUS.AKTOERID = AKTIVE_IDENTER.AKTORID
                         left join YTELSE_STATUS_FOR_BRUKER                     on YTELSE_STATUS_FOR_BRUKER.AKTOERID = AKTIVE_IDENTER.AKTORID
                         left join AO_KONTOR                                    on AO_KONTOR.AKTORID = AKTIVE_IDENTER.AKTORID
                         where AKTIVE_IDENTER.AKTORID = any (?::varchar[])
                """;

        return db.query(sql,
                (ResultSet rs) -> {
                    while (rs.next()) {
                        PortefoljebrukerOpensearchModell brukerOpensearchModell = mapTilPortefoljebrukerOpensearchModell(rs);
                        if (brukerOpensearchModell.getFnr() == null) {
                            continue; // NB: Dolly brukere kan ha kun aktoerId, dette vil også gjelde personer med kun NPID
                        }
                        result.add(brukerOpensearchModell);
                    }
                    return result;
                }, params);
    }

    @SneakyThrows
    private PortefoljebrukerOpensearchModell mapTilPortefoljebrukerOpensearchModell(ResultSet rs) {
        String fnr = rs.getString(AKTIVE_IDENTER_FNR);
        String utkast14aStatus = rs.getString(UTKAST_14A_STATUS_VEDTAKSTATUS);

        PortefoljebrukerOpensearchModell brukerOpensearchModell = new PortefoljebrukerOpensearchModell();
        brukerOpensearchModell.setFnr(fnr);
        brukerOpensearchModell.setAktoer_id(rs.getString(OPPFOLGING_DATA_AKTOERID));
        brukerOpensearchModell.setOppfolging(rs.getBoolean(OPPFOLGING_DATA_OPPFOLGING));
        brukerOpensearchModell.setNy_for_veileder(rs.getBoolean(OPPFOLGING_DATA_NY_FOR_VEILEDER));
        brukerOpensearchModell.setTildelt_tidspunkt(toLocalDateTimeOrNull(rs.getTimestamp(OPPFOLGING_DATA_TILDELT_TIDSPUNKT)));
        brukerOpensearchModell.setVeileder_id(rs.getString(OPPFOLGING_DATA_VEILEDERID));
        brukerOpensearchModell.setManuell_bruker(rs.getBoolean(OPPFOLGING_DATA_MANUELL) ? "MANUELL" : null);
        brukerOpensearchModell.setOppfolging_startdato(toIsoUTC(rs.getTimestamp(OPPFOLGING_DATA_STARTDATO)));
        brukerOpensearchModell.setVenterpasvarfrabruker(toIsoUTC(rs.getTimestamp(DIALOG_VENTER_PA_BRUKER)));
        brukerOpensearchModell.setVenterpasvarfranav(toIsoUTC(rs.getTimestamp(DIALOG_VENTER_PA_NAV)));
        brukerOpensearchModell.setUtkast_14a_status(Optional.ofNullable(utkast14aStatus)
                .map(Kafka14aStatusendring.Status::valueOf)
                .map(Kafka14aStatusendring::statusTilTekst)
                .orElse(null));
        brukerOpensearchModell.setUtkast_14a_status_endret(toIsoUTC(rs.getTimestamp(UTKAST_14A_STATUS_ENDRET_TIDSPUNKT)));
        brukerOpensearchModell.setUtkast_14a_ansvarlig_veileder(rs.getString(UTKAST_14A_STATUS_ANSVARLIG_VEILDERNAVN));
        brukerOpensearchModell.setYtelse(rs.getString(YTELSE_STATUS_FOR_BRUKER_YTELSE));
        brukerOpensearchModell.setUtlopsdato(toIsoUTC(rs.getTimestamp(YTELSE_STATUS_FOR_BRUKER_UTLOPSDATO)));
        brukerOpensearchModell.setDagputlopuke(rs.getObject(YTELSE_STATUS_FOR_BRUKER_DAGPUTLOPUKE, Integer.class));
        brukerOpensearchModell.setPermutlopuke(rs.getObject(YTELSE_STATUS_FOR_BRUKER_PERMUTLOPUKE, Integer.class));
        brukerOpensearchModell.setAapmaxtiduke(rs.getObject(YTELSE_STATUS_FOR_BRUKER_AAPMAXTIDUKE, Integer.class));
        brukerOpensearchModell.setAapunntakukerigjen(konverterDagerTilUker(rs.getObject(YTELSE_STATUS_FOR_BRUKER_AAPUNNTAKDAGERIGJEN, Integer.class)));
        brukerOpensearchModell.setEnhet_id(rs.getString(AO_KONTOR_KONTOR_ID));

        Date foedsels_dato = rs.getDate(BRUKER_DATA_FOEDSELSDATO);
        if (foedsels_dato != null) {
            flettInnDataFraPDL(rs, brukerOpensearchModell);
        } else if (isDevelopment().orElse(false)) {
            brukerOpensearchModell.setFnr(null); // Midlertidig forsikring for at brukere i q1 aldri har ekte data. Fjernes sammen med toggles, og bruk av inner join for brukerdata
        }

        return brukerOpensearchModell;
    }

    @SneakyThrows
    private void flettInnDataFraPDL(ResultSet rs, PortefoljebrukerOpensearchModell brukerOpensearchModell) {
        Date foedselsdato = rs.getDate(BRUKER_DATA_FOEDSELSDATO);
        String mellomnavn = rs.getString(BRUKER_DATA_MELLOMNAVN);
        String fornavn = rs.getString(BRUKER_DATA_FORNAVN);
        if (mellomnavn != null) {
            fornavn += " " + mellomnavn;
        }
        String etternavn = rs.getString(BRUKER_DATA_ETTERNAVN);

        String foedeland = rs.getString(BRUKER_DATA_FOEDELAND);
        String landGruppe = Landgruppe.getInstance().getLandgruppeForLandKode(foedeland);
        String foedelandFulltNavn = kodeverkService.getBeskrivelseForLandkode(foedeland);

        Date sikkerhetstiltakGyldigtil = rs.getDate(BRUKER_DATA_SIKKERHETSTILTAK_GYLDIGTIL);
        boolean showSikkerhetsTiltak = (sikkerhetstiltakGyldigtil == null || sikkerhetstiltakGyldigtil.toLocalDate().isAfter(LocalDate.now()));

        brukerOpensearchModell.setFornavn(fornavn);
        brukerOpensearchModell.setEtternavn(etternavn);
        brukerOpensearchModell.setFullt_navn(String.format("%s, %s", etternavn, fornavn));
        brukerOpensearchModell.setEr_doed(rs.getBoolean(BRUKER_DATA_ER_DOED));
        brukerOpensearchModell.setFodselsdag_i_mnd(foedselsdato.toLocalDate().getDayOfMonth());
        brukerOpensearchModell.setFodselsdato(lagFodselsdato(foedselsdato.toLocalDate()));
        brukerOpensearchModell.setFoedeland(foedeland);
        brukerOpensearchModell.setFoedelandFulltNavn(foedelandFulltNavn);
        brukerOpensearchModell.setKjonn(rs.getString(BRUKER_DATA_KJOENN));
        brukerOpensearchModell.setTalespraaktolk(rs.getString(BRUKER_DATA_TALESPRAAKTOLK));
        brukerOpensearchModell.setTegnspraaktolk(rs.getString(BRUKER_DATA_TEGNSPRAAKTOLK));
        brukerOpensearchModell.setTolkBehovSistOppdatert(DateUtils.toLocalDateOrNull(rs.getString(BRUKER_DATA_TOLKBEHOVSISTOPPDATERT)));
        brukerOpensearchModell.setLandgruppe((landGruppe != null && !landGruppe.isEmpty()) ? landGruppe : null);
        brukerOpensearchModell.setBydelsnummer(rs.getString(BRUKER_DATA_BYDELSNUMMER));
        brukerOpensearchModell.setKommunenummer(rs.getString(BRUKER_DATA_KOMMUNENUMMER));
        brukerOpensearchModell.setUtenlandskAdresse(rs.getString(BRUKER_DATA_UTENLANDSKADRESSE));
        brukerOpensearchModell.setHarUkjentBosted(rs.getBoolean(BRUKER_DATA_HARUKJENTBOSTED));
        brukerOpensearchModell.setBostedSistOppdatert(toLocalDateOrNull(rs.getString(BRUKER_DATA_BOSTEDSISTOPPDATERT)));
        brukerOpensearchModell.setSikkerhetstiltak(showSikkerhetsTiltak ? rs.getString(BRUKER_DATA_SIKKERHETSTILTAK_TYPE) : null);
        brukerOpensearchModell.setDiskresjonskode(rs.getString(BRUKER_DATA_DISKRESJONKODE));
    }
}
