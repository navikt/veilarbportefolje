package no.nav.pto.veilarbportefolje.opensearch

import no.nav.common.types.identer.AktorId
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

/**
 * Repository for statustabellen `PORTEFOLJEINDEKSERING_STATUS`.
 *
 * Holder oversikt over hvilke personer som skal indekseres, gjenværende forsøk (maks [MAKS_FORSOK] = 3)
 * og siste feiltype ([IndekseringFeiltype]).
 *
 * Bruker `FOR UPDATE SKIP LOCKED` ved bolkhenting for å hindre at parallelle kjøringer (for eksempel manuell
 * admin-kjøring samtidig med planlagt jobb) plukker opp de samme personene, og atomiske bulk-oppdateringer
 * for å oppdatere status og forsøksteller konsistent uten én spørring per person.
 */
@Repository
class PortefoljeindekseringStatusRepository(
    private val db: JdbcTemplate,
) {
    /**
     * Synkroniserer statustabellen mot aktive brukere i OPPFOLGING_DATA:
     * 1) Sletter brukere som ikke lenger er under oppfølging.
     * 2) Resetter eksisterende brukere til UBEHANDLET med ANTALL_FORSOK = 0.
     * 3) Setter inn nye brukere fra OPPFOLGING_DATA som UBEHANDLET.
     */
    @Transactional
    fun synkAktiveBrukere() {
        db.update(
            """
            DELETE FROM PORTEFOLJEINDEKSERING_STATUS s
            WHERE NOT EXISTS (
                SELECT 1
                FROM OPPFOLGING_DATA o
                WHERE o.AKTOERID = s.AKTORID
                  AND o.OPPFOLGING = TRUE
            )
            """.trimIndent(),
        )

        db.update(
            """
            UPDATE PORTEFOLJEINDEKSERING_STATUS
            SET STATUS = ?,
                ANTALL_FORSOK = 0,
                SIST_FEILTYPE = NULL,
                RAD_SIST_OPPDATERT = CURRENT_TIMESTAMP
            """.trimIndent(),
            IndekseringStatus.UBEHANDLET.name,
        )

        db.update(
            """
            INSERT INTO PORTEFOLJEINDEKSERING_STATUS (AKTORID, STATUS, ANTALL_FORSOK)
            SELECT o.AKTOERID, ?, 0
            FROM OPPFOLGING_DATA o
            WHERE o.OPPFOLGING = TRUE
              AND NOT EXISTS (
                  SELECT 1
                  FROM PORTEFOLJEINDEKSERING_STATUS s
                  WHERE s.AKTORID = o.AKTOERID
              )
            """.trimIndent(),
            IndekseringStatus.UBEHANDLET.name,
        )
    }

    /**
     * Henter inntil [maksAntall] ubehandlede personer og markerer dem som UNDER_BEHANDLING i én atomisk spørring.
     *
     * Bruker CTE (`WITH valgte`) med `FOR UPDATE SKIP LOCKED` for å låse radene uten å blokkere andre samtidige
     * kjøringer (de hopper over låste rader), og `RETURNING` for å få tilbake de faktiske aktørId-ene som ble oppdatert.
     */
    @Transactional
    fun hentUbehandletBolk(maksAntall: Int = OpensearchIndexer.BATCH_SIZE_LIMIT): Set<AktorId> {
        val aktorIder = db.query(
            """
            WITH valgte AS (
                SELECT AKTORID
                FROM PORTEFOLJEINDEKSERING_STATUS
                WHERE STATUS = ?
                ORDER BY RAD_SIST_OPPDATERT, AKTORID
                LIMIT ?
                FOR UPDATE SKIP LOCKED
            )
            UPDATE PORTEFOLJEINDEKSERING_STATUS s
            SET STATUS = ?,
                RAD_SIST_OPPDATERT = CURRENT_TIMESTAMP
            FROM valgte
            WHERE s.AKTORID = valgte.AKTORID
            RETURNING s.AKTORID
            """.trimIndent(),
            { rs, _ -> AktorId.of(rs.getString("AKTORID")) },
            IndekseringStatus.UBEHANDLET.name,
            maksAntall,
            IndekseringStatus.UNDER_BEHANDLING.name,
        )
        return aktorIder.toSet()
    }

    fun markerIndeksert(aktorIder: Set<AktorId>) {
        if (aktorIder.isEmpty()) return
        val parameter = aktorIder.joinToString(",", "{", "}") { it.get() }
        db.update(
            """
            UPDATE PORTEFOLJEINDEKSERING_STATUS
            SET STATUS = ?,
                SIST_FEILTYPE = NULL,
                RAD_SIST_OPPDATERT = CURRENT_TIMESTAMP
            WHERE AKTORID = ANY (?::TEXT[])
            """.trimIndent(),
            IndekseringStatus.INDEKSERT.name,
            parameter,
        )
    }

    /**
     * Øker ANTALL_FORSOK med 1 i bulk. Hvis ANTALL_FORSOK >= MAKS_FORSOK settes STATUS = FEILET,
     * ellers settes STATUS tilbake til UBEHANDLET for nytt forsøk i senere batch.
     * Returnerer antall personer som nådde grensen og ble satt til FEILET.
     *
     * Bruker CTE (`WITH oppdatert`) med `UPDATE ... RETURNING STATUS` for å oppdatere og telle hvor mange som
     * ble satt til FEILET i én atomisk databaseoperasjon.
     */
    fun markerFeilet(aktorIder: Set<AktorId>, feiltype: IndekseringFeiltype): Int {
        if (aktorIder.isEmpty()) return 0
        val parameter = aktorIder.joinToString(",", "{", "}") { it.get() }
        val permanentFeilet = db.queryForObject(
            """
            WITH oppdatert AS (
                UPDATE PORTEFOLJEINDEKSERING_STATUS
                SET ANTALL_FORSOK = ANTALL_FORSOK + 1,
                    STATUS = CASE
                        WHEN ANTALL_FORSOK + 1 >= ? THEN ?
                        ELSE ?
                    END,
                    SIST_FEILTYPE = ?,
                    RAD_SIST_OPPDATERT = CURRENT_TIMESTAMP
                WHERE AKTORID = ANY (?::TEXT[])
                RETURNING STATUS
            )
            SELECT COUNT(*) FROM oppdatert WHERE STATUS = ?
            """.trimIndent(),
            Int::class.java,
            MAKS_FORSOK,
            IndekseringStatus.FEILET.name,
            IndekseringStatus.UBEHANDLET.name,
            feiltype.name,
            parameter,
            IndekseringStatus.FEILET.name,
        )
        return permanentFeilet ?: 0
    }

    fun markerGjenvaerendeSomFeilet(feiltype: IndekseringFeiltype): Int {
        return db.update(
            """
            UPDATE PORTEFOLJEINDEKSERING_STATUS
            SET STATUS = ?,
                SIST_FEILTYPE = ?,
                RAD_SIST_OPPDATERT = CURRENT_TIMESTAMP
            WHERE STATUS IN (?, ?)
            """.trimIndent(),
            IndekseringStatus.FEILET.name,
            feiltype.name,
            IndekseringStatus.UBEHANDLET.name,
            IndekseringStatus.UNDER_BEHANDLING.name,
        )
    }

    fun antallUbehandlet(): Int {
        return db.queryForObject(
            "SELECT COUNT(*) FROM PORTEFOLJEINDEKSERING_STATUS WHERE STATUS = ?",
            Int::class.java,
            IndekseringStatus.UBEHANDLET.name,
        ) ?: 0
    }

    fun antallPermanentFeilet(): Int {
        return db.queryForObject(
            "SELECT COUNT(*) FROM PORTEFOLJEINDEKSERING_STATUS WHERE STATUS = ?",
            Int::class.java,
            IndekseringStatus.FEILET.name,
        ) ?: 0
    }

    companion object {
        const val MAKS_FORSOK = 3
    }
}
