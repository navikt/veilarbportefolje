package no.nav.pto.veilarbportefolje.oppfolgingsbruker;

import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.types.identer.AktorId;
import no.nav.common.types.identer.Fnr;
import no.nav.pto.veilarbportefolje.auth.BrukerinnsynTilganger;
import no.nav.pto.veilarbportefolje.database.PostgresTable;
import no.nav.pto.veilarbportefolje.domene.NavKontor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;


import static no.nav.pto.veilarbportefolje.database.PostgresTable.OPPFOLGINGSBRUKER_ARENA_V2.*;
import static no.nav.pto.veilarbportefolje.postgres.PostgresUtils.queryForObjectOrNull;
import static no.nav.pto.veilarbportefolje.util.DateUtils.toTimestamp;
import static no.nav.pto.veilarbportefolje.util.DateUtils.toZonedDateTime;

@Slf4j
@Repository
@RequiredArgsConstructor
public class OppfolgingsbrukerRepositoryV3 {
    private final JdbcTemplate db;
    @Qualifier("PostgresNamedJdbcReadOnly")
    private final NamedParameterJdbcTemplate dbNamed;

    @Transactional
    public int leggTilEllerEndreOppfolgingsbruker(OppfolgingsbrukerEntity oppfolgingsbruker, NavKontor navKontor, AktorId aktorId, List<Fnr> alleFnrIdenter) {
        if (oppfolgingsbruker == null || oppfolgingsbruker.fodselsnr() == null) {
            return 0;
        }

        String fnr = oppfolgingsbruker.fodselsnr();
        List<Fnr> identer = Stream.concat(alleFnrIdenter.stream(), Stream.of(Fnr.of(fnr)))
                .map(Fnr::get)
                .distinct()
                .map(Fnr::of)
                .toList();

        Optional<ZonedDateTime> sistEndretDato = getSisteEndretDatoForUpdate(identer);
        if (oppfolgingsbruker.endret_dato() == null || (sistEndretDato.isPresent() && sistEndretDato.get().isAfter(oppfolgingsbruker.endret_dato()))) {
            return 0;
        }

        slettOppfolgingsbruker(identer.stream().filter(ident -> !ident.get().equals(fnr)).toList());
        var rowsChanged = upsert(oppfolgingsbruker);
        if (navKontor != null) upsertNavKontor(aktorId, Fnr.of(fnr), navKontor);
        return rowsChanged;
    }

    public int slettOppfolgingsbruker(List<Fnr> fnrIdenter) {
        if (fnrIdenter.isEmpty()) {
            return 0;
        }
        return db.update(
                String.format("DELETE FROM %s WHERE fodselsnr = ANY (?::varchar[])", PostgresTable.OPPFOLGINGSBRUKER_ARENA_V2.TABLE_NAME),
                fnrListParam(fnrIdenter)
        );
    }

    private Optional<ZonedDateTime> getSisteEndretDatoForUpdate(List<Fnr> fnrIdenter) {
        String sql = "SELECT endret_dato FROM oppfolgingsbruker_arena_v2 WHERE fodselsnr = ANY (?::varchar[]) for update";
        return db.query(sql, this::mapTilZonedDateTime, fnrListParam(fnrIdenter))
                .stream()
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder());
    }

    private static String fnrListParam(List<Fnr> fnrIdenter) {
        return identListParam(fnrIdenter.stream().map(Fnr::get).toList());
    }

    private static String identListParam(List<String> identer) {
        return identer.stream().collect(Collectors.joining(",", "{", "}"));
    }


    private int upsert(OppfolgingsbrukerEntity oppfolgingsbruker) {
        return db.update("""
                        INSERT INTO oppfolgingsbruker_arena_v2(
                        fodselsnr, formidlingsgruppekode, iserv_fra_dato,
                        nav_kontor,
                        kvalifiseringsgruppekode, rettighetsgruppekode,
                        hovedmaalkode,
                        endret_dato)
                        VALUES(?,?,?,?,?,?,?,?)
                        ON CONFLICT (fodselsnr) DO UPDATE SET(
                        formidlingsgruppekode, iserv_fra_dato,
                        nav_kontor,
                        kvalifiseringsgruppekode, rettighetsgruppekode,
                        hovedmaalkode,
                        endret_dato)
                        = (excluded.formidlingsgruppekode, excluded.iserv_fra_dato,
                        excluded.nav_kontor,
                        excluded.kvalifiseringsgruppekode, excluded.rettighetsgruppekode,
                        excluded.hovedmaalkode,
                        excluded.endret_dato)
                        """,
                oppfolgingsbruker.fodselsnr(), oppfolgingsbruker.formidlingsgruppekode(), toTimestamp(oppfolgingsbruker.iserv_fra_dato()),
                oppfolgingsbruker.nav_kontor(),
                oppfolgingsbruker.kvalifiseringsgruppekode(), oppfolgingsbruker.rettighetsgruppekode(),
                oppfolgingsbruker.hovedmaalkode(),
                toTimestamp(oppfolgingsbruker.endret_dato())
        );
    }

    public Map<String, OppfolgingsbrukerEntity> hentOppfolgingsbrukerPerIdent(List<String> fnrs) {
        if (fnrs.isEmpty()) {
            return Map.of();
        }
        return db.query(
                        "SELECT * FROM oppfolgingsbruker_arena_v2 WHERE fodselsnr = ANY (?::varchar[])",
                        (rs, i) -> new OppfolgingsbrukerEntity(
                                rs.getString(FODSELSNR),
                                rs.getString(FORMIDLINGSGRUPPEKODE),
                                toZonedDateTime(rs.getTimestamp(ISERV_FRA_DATO)),
                                rs.getString(NAV_KONTOR),
                                rs.getString(KVALIFISERINGSGRUPPEKODE),
                                rs.getString(RETTIGHETSGRUPPEKODE),
                                rs.getString(HOVEDMAALKODE),
                                toZonedDateTime(rs.getTimestamp(ENDRET_DATO))
                        ),
                        identListParam(fnrs))
                .stream()
                .collect(Collectors.toMap(OppfolgingsbrukerEntity::fodselsnr, entity -> entity));
    }

    @SneakyThrows
    private ZonedDateTime mapTilZonedDateTime(ResultSet rs, int row) {
        return toZonedDateTime(rs.getTimestamp(ENDRET_DATO));
    }

    public List<String> finnSkjulteBrukere(List<String> fnrListe, BrukerinnsynTilganger brukerInnsynTilganger) {
        var params = new MapSqlParameterSource();
        params.addValue("fnrListe", identListParam(fnrListe));
        params.addValue("tilgangTilEgenAnsatt", brukerInnsynTilganger.tilgangTilSkjerming());
        params.addValue("tilgangTilAdressebeskyttelseStrengtFortrolig", brukerInnsynTilganger.tilgangTilAdressebeskyttelseStrengtFortrolig());
        params.addValue("tilgangTilAdressebeskyttelseFortrolig", brukerInnsynTilganger.tilgangTilAdressebeskyttelseFortrolig());

        // Sjekker skjerming også på historiske identer, om det finnes flere prioriteres data på aktiv ident, deretter på skjermet_fra dato.
        // Bruker_data blir alltid oppdatert til aktivt fnr så her sjekker vi ikke på historiske identer.
        return dbNamed.queryForList("""
                with innsendt as (
                    select unnest(:fnrListe::varchar[]) as fnr
                ),
                identer as (
                    select innsendt.fnr, alle_fnr.ident, alle_fnr.historisk
                    from innsendt
                    inner join bruker_identer oppslag on oppslag.ident = innsendt.fnr
                    inner join bruker_identer alle_fnr on alle_fnr.person = oppslag.person and alle_fnr.gruppe = 'FOLKEREGISTERIDENT'
                ),
                skjerming as (
                    select distinct on (identer.fnr) identer.fnr, ns.er_skjermet
                    from identer
                    inner join nom_skjerming ns on ns.fodselsnr = identer.ident
                    order by identer.fnr, identer.historisk, ns.skjermet_fra desc nulls last
                )
                select innsendt.fnr
                from innsendt
                left join skjerming on skjerming.fnr = innsendt.fnr
                left join bruker_data bd on bd.freg_ident = innsendt.fnr
                where (bd.diskresjonkode in ('6', '19') AND NOT :tilgangTilAdressebeskyttelseStrengtFortrolig::boolean)
                   OR (bd.diskresjonkode = '7' AND NOT :tilgangTilAdressebeskyttelseFortrolig::boolean)
                   OR (skjerming.er_skjermet AND NOT :tilgangTilEgenAnsatt::boolean)
                """, params, String.class);
    }



    // Nav kontor fra ao_kontor tabell - dette bør flyttes et mer fornuftig sted etterhvert
    public void upsertNavKontor(AktorId aktorId, Fnr fnr, NavKontor navKontor) {
        var params = new MapSqlParameterSource()
                .addValue("ident", fnr.get())
                .addValue("navKontor", navKontor.getValue())
                .addValue("aktorId", aktorId.get());
        dbNamed.update("""
                    INSERT INTO ao_kontor (ident, kontor_id, aktorid) VALUES (:ident, :navKontor, :aktorId)
                    ON CONFLICT (aktorid) DO UPDATE SET ident = EXCLUDED.ident, kontor_id = EXCLUDED.kontor_id, updated_at = CURRENT_TIMESTAMP
                """, params);
    }

    public void slettNavKontor(AktorId aktorId) {
        var params = new MapSqlParameterSource()
                .addValue("aktorId", aktorId.get());
        dbNamed.update("""
                    DELETE FROM ao_kontor WHERE aktorid = :aktorId
                """, params);
    }

    public Optional<NavKontor> hentNavKontor(AktorId aktorId) {
        var sql = """
            SELECT kontor_id FROM ao_kontor
            WHERE aktorid = :aktorId
                """;
        var params = new MapSqlParameterSource()
            .addValue("aktorId", aktorId.get());
        return Optional.ofNullable(
                queryForObjectOrNull(
                        () -> dbNamed.queryForObject(sql, params, (rs, i) ->
                                NavKontor.navKontorOrNull(rs.getString("kontor_id")))
                ));
    }

    public Map<AktorId, NavKontor> hentNavKontorForBrukere(Set<AktorId> aktorIder) {
        if (aktorIder.isEmpty()) {
            return Map.of();
        }
        var sql = """
            SELECT aktorid, kontor_id FROM ao_kontor
            WHERE aktorid = ANY (:aktorIder::varchar[])
                """;
        var params = new MapSqlParameterSource()
                .addValue("aktorIder", identListParam(aktorIder.stream().map(AktorId::get).toList()));
        Map<AktorId, NavKontor> result = new HashMap<>();
        dbNamed.query(sql, params, rs -> {
            NavKontor navKontor = NavKontor.navKontorOrNull(rs.getString("kontor_id"));
            if (navKontor != null) {
                result.put(AktorId.of(rs.getString("aktorid")), navKontor);
            }
        });
        return result;
    }
}
