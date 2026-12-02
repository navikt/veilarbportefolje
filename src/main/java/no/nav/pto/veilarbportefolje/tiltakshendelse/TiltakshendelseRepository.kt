package no.nav.pto.veilarbportefolje.tiltakshendelse

import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.database.PostgresTable.TILTAKSHENDELSE
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakshendelse
import no.nav.pto.veilarbportefolje.tiltakshendelse.dto.input.KafkaTiltakshendelse
import no.nav.pto.veilarbportefolje.util.SecureLog.secureLog
import org.springframework.dao.EmptyResultDataAccessException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.*

@Repository
class TiltakshendelseRepository(private val db: JdbcTemplate) {

    fun tryLagreTiltakshendelseOgSjekkOmDenErEldst(
        tiltakshendelseData: KafkaTiltakshendelse,
        fnrIdenter: List<Fnr>
    ): Boolean {
        verifiserTiltakshendelseTilhorerSammePerson(fnrIdenter, tiltakshendelseData.id)
        upsertTiltakshendelseOgSjekkOmDenErEldst(tiltakshendelseData)
        return hentEldsteTiltakshendelse(fnrIdenter)?.id == tiltakshendelseData.id
    }

    fun upsertTiltakshendelseOgSjekkOmDenErEldst(tiltakshendelse: KafkaTiltakshendelse) {
        try {
            db.update(
                """
                    INSERT INTO tiltakshendelse
                       (${TILTAKSHENDELSE.ID}, 
                        ${TILTAKSHENDELSE.FNR}, 
                        ${TILTAKSHENDELSE.OPPRETTET}, 
                        ${TILTAKSHENDELSE.TEKST}, 
                        ${TILTAKSHENDELSE.LENKE}, 
                        ${TILTAKSHENDELSE.TILTAKSTYPE}, 
                        ${TILTAKSHENDELSE.AVSENDER}, 
                        ${TILTAKSHENDELSE.SIST_ENDRET}
                        )          
                    VALUES (?, ?, ?, ?, ?, ?, ?, now())
                    ON CONFLICT (id)
                    DO UPDATE SET (
                        ${TILTAKSHENDELSE.FNR}, 
                        ${TILTAKSHENDELSE.OPPRETTET}, 
                        ${TILTAKSHENDELSE.TEKST}, 
                        ${TILTAKSHENDELSE.LENKE}, 
                        ${TILTAKSHENDELSE.TILTAKSTYPE}, 
                        ${TILTAKSHENDELSE.AVSENDER}, 
                        ${TILTAKSHENDELSE.SIST_ENDRET}
                    ) = (excluded.${TILTAKSHENDELSE.FNR},
                        excluded.${TILTAKSHENDELSE.OPPRETTET},
                        excluded.${TILTAKSHENDELSE.TEKST},
                        excluded.${TILTAKSHENDELSE.LENKE},
                        excluded.${TILTAKSHENDELSE.TILTAKSTYPE},
                        excluded.${TILTAKSHENDELSE.AVSENDER}, 
                        excluded.${TILTAKSHENDELSE.SIST_ENDRET}
                    )""".trimIndent(),
                tiltakshendelse.id,
                tiltakshendelse.fnr.toString(),
                tiltakshendelse.opprettet,
                tiltakshendelse.tekst,
                tiltakshendelse.lenke,
                tiltakshendelse.tiltakstype.name,
                tiltakshendelse.avsender.name
            )
        } catch (e: Exception) {
            secureLog.error("Kunne ikke lagre tiltakshendelse for hendelsesid: ${tiltakshendelse.id}", e)
            throw RuntimeException("Kunne ikke lagre tiltakshendelse for hendelsesid: ${tiltakshendelse.id}")
        }
    }

    fun slettTiltakshendelseOgHentEldste(tiltakshendelseId: UUID, fnrIdenter: List<Fnr>): Tiltakshendelse? {
        verifiserTiltakshendelseTilhorerSammePerson(fnrIdenter, tiltakshendelseId)
        val sql = "DELETE FROM tiltakshendelse WHERE id = ?"
        try {
            db.update(sql, tiltakshendelseId)
            return hentEldsteTiltakshendelse(fnrIdenter)
        } catch (e: KunneIkkeHenteEldsteTiltakhendelseException) {
            throw e
        } catch (e: Exception) {
            secureLog.error("Kunne ikke slette tiltakshendelse med id: $tiltakshendelseId", e)
            throw RuntimeException("Kunne ikke slette tiltakshendelse med id: $tiltakshendelseId")
        }
    }

    fun hentAlleTiltakshendelser(): List<Tiltakshendelse> {
        val sql = "SELECT * FROM tiltakshendelse"

        try {
            return db.queryForList(sql).stream()
                .map { rs: Map<String, Any?> -> TiltakshendelseMapper.tiltakshendelseMapper(rs) }
                .toList()
        } catch (e: Exception) {
            secureLog.error("Kunne ikke hente alle tiltakshendelser.", e)
            throw RuntimeException("Kunne ikke hente alle tiltakshendelser.")
        }
    }

    /**
     * "Eldste tiltakshendelse" er den hendelsen med eldst opprettet-dato på tvers av alle fnr-identer for personen,
     * ikkje nødvendigvis den fyrste som vart lagra i databasen.
     * */
    fun hentEldsteTiltakshendelse(fnrIdenter: List<Fnr>): Tiltakshendelse? {
        if (fnrIdenter.isEmpty()) return null

        val sql = """
            SELECT id, fnr, opprettet, tekst, lenke, tiltakstype_kode, avsender, sist_endret
              FROM tiltakshendelse
              WHERE fnr = ANY (?::varchar[])
            ORDER BY opprettet LIMIT 1
        """.trimIndent()

        return try {
            db.queryForObject(sql, TiltakshendelseMapper::tiltakshendelseMapper, fnrListParam(fnrIdenter))
        } catch (e: EmptyResultDataAccessException) {
            null
        } catch (e: Error) {
            secureLog.error("Kunne ikke hente eldste tiltakshendelse for bruker.", e)
            throw KunneIkkeHenteEldsteTiltakhendelseException("Kunne ikke hente eldste tiltakshendelse for bruker.")
        }
    }

    fun hentTiltakshendelserForIdenter(fnrs: List<String>): List<Tiltakshendelse> {
        if (fnrs.isEmpty()) return emptyList()

        return db.query(
            """
            SELECT id, fnr, opprettet, tekst, lenke, tiltakstype_kode, avsender, sist_endret
              FROM tiltakshendelse
              WHERE fnr = ANY (?::varchar[])
            """.trimIndent(),
            TiltakshendelseMapper::tiltakshendelseMapper,
            fnrs.joinToString(",", "{", "}")
        )
    }

    fun verifiserTiltakshendelseTilhorerSammePerson(fnrIdenterPaaNyTiltakshendelsemelding: List<Fnr>, tiltakshendelseId: UUID) {
        val lagretFnrPaTiltakshendelse: String? = try {
            val sql = "SELECT fnr FROM tiltakshendelse WHERE id = ?"
            db.queryForObject(sql, String::class.java, tiltakshendelseId)
        } catch (_: Exception) {
            //finnes det ingen tiltakshendelse med id, så er alt ok
            return
        }
        if (fnrIdenterPaaNyTiltakshendelsemelding.none { it.get() == lagretFnrPaTiltakshendelse }) {
            secureLog.error("Tiltakshendelse med id $tiltakshendelseId tilhører ikke samme person som fnr-identer $fnrIdenterPaaNyTiltakshendelsemelding")
            throw TiltakshendelseTilhorerIkkePersonException("Tiltakshendelse tilhører ikke samme person som allerede er lagret i database")
        }
    }

    private fun fnrListParam(fnrIdenter: List<Fnr>): String =
        fnrIdenter.joinToString(separator = ",", prefix = "{", postfix = "}") { it.get() }
}

class KunneIkkeHenteEldsteTiltakhendelseException(message: String) : RuntimeException(message)
class TiltakshendelseTilhorerIkkePersonException(message: String) : RuntimeException(message)
