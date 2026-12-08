package no.nav.pto.veilarbportefolje.cv

import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.database.PostgresTable.BRUKER_REGISTRERT_CV.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant

@Repository
class CVRepositoryV2(
    private val db: JdbcTemplate
) {
    fun upsertCvRegistrert(fnr: Fnr, cvSistEndret: Timestamp?, cvEksisterer: Boolean): Int {
        return db.update(
            """
            INSERT INTO $TABLE_NAME
            ($FNR, $CV_EKSISTERER, $CV_SIST_ENDRET, $SISTE_MELDING_MOTTATT) VALUES (?, ?, ?, ?)
            ON CONFLICT ($FNR) DO UPDATE SET ($CV_EKSISTERER, $CV_SIST_ENDRET, $SISTE_MELDING_MOTTATT)
            = (excluded.$CV_EKSISTERER, excluded.$CV_SIST_ENDRET, excluded.$SISTE_MELDING_MOTTATT)
            """,
            fnr.get(), cvEksisterer, cvSistEndret, Timestamp.from(Instant.now())
        )
    }

    fun slettCvRegistrert(fnrIdenter: List<Fnr>): List<Fnr> {
        if (fnrIdenter.isEmpty()) {
            return emptyList()
        }
        return db.query(
            "DELETE FROM $TABLE_NAME WHERE $FNR = ANY (?::varchar[]) RETURNING $FNR",
            { rs, _ -> Fnr.of(rs.getString(FNR)) },
            fnrListParam(fnrIdenter)
        )
    }

    fun hentCvPerIdent(fnrs: List<String>): Map<String, CvRegistrertEntity> {
        if (fnrs.isEmpty()) return emptyMap()

        return db.query(
            "SELECT $FNR, $CV_EKSISTERER, $CV_SIST_ENDRET, $SISTE_MELDING_MOTTATT FROM $TABLE_NAME WHERE $FNR = ANY (?::varchar[])",
            { rs, _ ->
                CvRegistrertEntity(
                    fnr = rs.getString(FNR),
                    cvEksisterer = rs.getBoolean(CV_EKSISTERER),
                    cvSistEndret = rs.getTimestamp(CV_SIST_ENDRET)?.toLocalDateTime(),
                    sisteMeldingMottatt = rs.getTimestamp(SISTE_MELDING_MOTTATT)?.toLocalDateTime(),
                )
            },
            fnrs.joinToString(",", "{", "}")
        ).associateBy { it.fnr }
    }

    private fun fnrListParam(fnrIdenter: List<Fnr>): String =
        fnrIdenter.joinToString(separator = ",", prefix = "{", postfix = "}") { it.get() }
}
