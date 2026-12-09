package no.nav.pto.veilarbportefolje.arenapakafka.ytelser;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import no.nav.common.types.identer.AktorId;
import no.nav.pto.veilarbportefolje.domene.YtelseMapping;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Repository
@RequiredArgsConstructor
public class YtelsesStatusRepositoryV2 {
    private final JdbcTemplate db;

    public void upsertYtelseStatus(ArenaYtelserBrukerdata brukerdata) {
        String ytelse = Optional.ofNullable(brukerdata.getYtelse()).map(YtelseMapping::toString).orElse(null);

        db.update("""
                        INSERT INTO YTELSE_STATUS_FOR_BRUKER
                        (AKTOERID, YTELSE, UTLOPSDATO, DAGPUTLOPUKE, PERMUTLOPUKE, AAPMAXTIDUKE, AAPUNNTAKDAGERIGJEN, ANTALLDAGERIGJEN, ENDRET_DATO)
                        VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (AKTOERID)
                        DO UPDATE SET (YTELSE, UTLOPSDATO, DAGPUTLOPUKE, PERMUTLOPUKE, AAPMAXTIDUKE, AAPUNNTAKDAGERIGJEN, ANTALLDAGERIGJEN, ENDRET_DATO) = (?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                brukerdata.getAktoerid(), ytelse, brukerdata.getUtlopsdato(), brukerdata.getDagputlopUke(), brukerdata.getPermutlopUke(), brukerdata.getAapmaxtidUke(), brukerdata.getAapUnntakDagerIgjen(), brukerdata.getAapmaxtidDager(), brukerdata.getEndretDato(),
                ytelse, brukerdata.getUtlopsdato(), brukerdata.getDagputlopUke(), brukerdata.getPermutlopUke(), brukerdata.getAapmaxtidUke(), brukerdata.getAapUnntakDagerIgjen(), brukerdata.getAapmaxtidDager(), brukerdata.getEndretDato()
        );
    }

    public Map<String, AapOrdinerGrunnlag> hentAapOrdinerGrunnlagPerAktorId(List<String> aktorIder) {
        if (aktorIder.isEmpty()) {
            return Map.of();
        }
        return db.query("""
                                SELECT aktoerid, aapmaxtiduke, antalldagerigjen, endret_dato
                                FROM ytelse_status_for_bruker
                                WHERE aktoerid = ANY (?::varchar[])
                                """,
                        (rs, i) -> new AapOrdinerGrunnlag(
                                rs.getString("aktoerid"),
                                rs.getTimestamp("endret_dato"),
                                rs.getInt("aapmaxtiduke"),
                                rs.getInt("antalldagerigjen")
                        ),
                        aktorIder.stream().collect(Collectors.joining(",", "{", "}")))
                .stream()
                .collect(Collectors.toMap(AapOrdinerGrunnlag::aktorId, grunnlag -> grunnlag));
    }

    public record AapOrdinerGrunnlag(String aktorId, Timestamp endretDato, int aapmaxtiduke, int antalldagerigjen) {
    }

    public void slettYtelseStatus(AktorId aktorid) {
        db.update("delete from ytelse_status_for_bruker where aktoerid = ?", aktorid.get());
    }
}
