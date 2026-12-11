package no.nav.pto.veilarbportefolje.persononinfo.barnUnder18Aar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.types.identer.Fnr;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static no.nav.pto.veilarbportefolje.postgres.PostgresUtils.queryForObjectOrNull;
import static no.nav.pto.veilarbportefolje.util.DateUtils.alderFraFodselsdato;
import static no.nav.pto.veilarbportefolje.util.DateUtils.toLocalDateOrNull;
import static no.nav.pto.veilarbportefolje.util.SecureLog.secureLog;

@Slf4j
@Repository
@RequiredArgsConstructor
public class BarnUnder18AarRepository {

    @Qualifier("PostgresJdbcReadOnly")
    private final JdbcTemplate dbReadOnly;

    private final JdbcTemplate db;

    public List<Fnr> hentForeldreansvarForPerson(Fnr fnrForesatt) {
        try {
            return dbReadOnly.queryForList("""
                    SELECT barn_ident FROM foreldreansvar WHERE FORESATT_IDENT = ?
                    """, String.class, fnrForesatt.get()).stream().map(Fnr::of).toList();
        } catch (Exception e) {
            log.error("Can't fetch foreldre ansvar " + e, e);
            return List.of();
        }
    }

    public List<Fnr> hentForeldreTilBarn(Fnr fnrBarn) {
        try {
            return dbReadOnly.queryForList("""
                    SELECT FORESATT_IDENT FROM foreldreansvar WHERE BARN_IDENT = ?
                    """, String.class, fnrBarn.get()).stream().map(Fnr::of).toList();
        } catch (Exception e) {
            log.error("Can't fetch foreldre ansvar " + e, e);
            return List.of();
        }
    }

    public List<Fnr> hentAlleBarnOver18() {
        return dbReadOnly.queryForList("""
                    SELECT barn_ident  FROM bruker_data_barn WHERE BARN_FOEDSELSDATO <= NOW() - INTERVAL '18 YEARS';
                """, String.class).stream().map(Fnr::of).toList();
    }

    public Boolean finnesBarnIForeldreansvar(Fnr fnrBarn) {
        return Optional.ofNullable(
                queryForObjectOrNull(() -> db.queryForObject("""
                        SELECT foresatt_ident FROM foreldreansvar WHERE barn_ident = ? LIMIT 1
                        """, (rs, row) -> !rs.getString("foresatt_ident").isEmpty(), fnrBarn.get()))
        ).orElse(false);
    }

    public Boolean finnesBarnIForeldreansvar(List<Fnr> fnrBarn) {
        String fnrsparam = fnrBarn.stream().map(Fnr::get).collect(Collectors.joining(",", "{", "}"));

        return Optional.ofNullable(
                queryForObjectOrNull(() -> db.queryForObject("""
                        SELECT foresatt_ident FROM foreldreansvar WHERE barn_ident = any (?::varchar[]) LIMIT 1
                        """, (rs, row) -> !rs.getString("foresatt_ident").isEmpty(), fnrsparam))
        ).orElse(false);
    }

    public void lagreBarnData(Fnr barnIdent, LocalDate barnFoedselsdato, String diskresjonskode) {
        try {
            db.update("""
                    INSERT INTO bruker_data_barn (barn_ident, barn_foedselsdato, barn_diskresjonkode)
                    VALUES(?,?,?) ON CONFLICT (barn_ident) DO UPDATE SET (barn_foedselsdato, barn_diskresjonkode) = (excluded.barn_foedselsdato, excluded.barn_diskresjonkode)
                     """, barnIdent.get(), barnFoedselsdato, diskresjonskode);
        } catch (Exception e) {
            secureLog.error("Can't update barn data " + e, e);
            throw new RuntimeException("Can't update barn data ");
        }

    }

    public void oppdatereBarnIdent(Fnr nyIdentBarn, List<Fnr> inaktiveIdenterBarn) {
        if (inaktiveIdenterBarn.isEmpty()) {
            return;
        }
        String inaktiveIdenterBarnStr = inaktiveIdenterBarn.stream().map(Fnr::get).collect(Collectors.joining(",", "{", "}"));
        db.update("""
                UPDATE bruker_data_barn SET barn_ident = ? WHERE barn_ident = ANY (?::varchar[])
                 """, nyIdentBarn.get(), inaktiveIdenterBarnStr);
    }

    public void lagreForeldreansvar(Fnr foresattIdent, Fnr barnIdent) {
        db.update("""
                INSERT INTO foreldreansvar (foresatt_ident, barn_ident)
                VALUES(?,?) ON CONFLICT (foresatt_ident, barn_ident) DO NOTHING 
                 """, foresattIdent.get(), barnIdent.get());
    }

    public boolean slettForeldreansvar(Fnr fnrForesatt, Fnr fnrBarn) {
        int affectedRows = db.update("""
                DELETE FROM foreldreansvar WHERE foresatt_ident = ? AND barn_ident = ?
                 """, fnrForesatt.get(), fnrBarn.get());

        return affectedRows > 0;
    }

    public void slettForeldreansvar(Fnr fnrBarn) {
        db.update("""
                DELETE FROM foreldreansvar WHERE barn_ident = ?
                 """, fnrBarn.get());
    }

    public void slettBarnData(Fnr fnrBarn) {
        db.update("""
                DELETE FROM bruker_data_barn WHERE barn_ident = ?
                 """, fnrBarn.get());
    }

    public BarnUnder18AarData hentInfoOmBarn(Fnr fnrBarn) {
        try {
            return queryForObjectOrNull(() -> dbReadOnly.queryForObject(
                    "SELECT * FROM bruker_data_barn WHERE barn_ident = ?",
                    (rs, row) -> new BarnUnder18AarData(
                            alderFraFodselsdato(toLocalDateOrNull(rs.getDate("BARN_FOEDSELSDATO"))),
                            rs.getString("BARN_DISKRESJONKODE")
                    ),
                    fnrBarn.get())
            );
        } catch (Exception e) {
            log.error("Can't get info about barn under 18 " + e, e);
            return null;
        }
    }

    /**
     * Henter alder og diskresjonskode for alle barn under 18 år knyttet til [fnrForeldre] i én bulk-spørring
     * (`JOIN` mellom `foreldreansvar` og `bruker_data_barn`), i stedet for N+1-oppslag per forelder og barn.
     */
    public Map<Fnr, List<BarnUnder18AarData>> hentBarnUnder18AarForForeldre(List<Fnr> fnrForeldre) {
        if (fnrForeldre == null || fnrForeldre.isEmpty()) {
            return Map.of();
        }
        Map<Fnr, List<BarnUnder18AarData>> result = new HashMap<>(fnrForeldre.size());
        fnrForeldre.forEach(fnr -> result.put(fnr, new ArrayList<>()));

        String fnrParam = fnrForeldre.stream().map(Fnr::get).collect(Collectors.joining(",", "{", "}"));
        try {
            dbReadOnly.query(
                    """
                    SELECT f.foresatt_ident, b.barn_foedselsdato, b.barn_diskresjonkode
                    FROM foreldreansvar f
                    INNER JOIN bruker_data_barn b ON f.barn_ident = b.barn_ident
                    WHERE f.foresatt_ident = ANY (?::varchar[])
                    """,
                    rs -> {
                        Fnr foresattFnr = Fnr.of(rs.getString("foresatt_ident"));
                        BarnUnder18AarData barnData = new BarnUnder18AarData(
                                alderFraFodselsdato(toLocalDateOrNull(rs.getDate("barn_foedselsdato"))),
                                rs.getString("barn_diskresjonkode")
                        );
                        result.get(foresattFnr).add(barnData);
                    },
                    fnrParam
            );
        } catch (Exception e) {
            log.error("Can't fetch barn under 18 in bulk " + e, e);
        }
        return result;
    }
}


