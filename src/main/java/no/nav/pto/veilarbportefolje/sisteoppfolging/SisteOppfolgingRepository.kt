package no.nav.pto.veilarbportefolje.sisteoppfolging

import no.nav.pto.veilarbportefolje.database.PostgresTable.SISTE_OPPFOLGING_HENDELSE_AKTIVITET
import no.nav.pto.veilarbportefolje.database.PostgresTable.SISTE_OPPFOLGING_HENDELSE_DIALOG
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.DialogForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SisteOppfolging
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SisteOppfolgingForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SisteOppfolgingReferanseForOpensearch
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class SisteOppfolgingRepository(
    private val namedDb: NamedParameterJdbcTemplate,
) {
    fun hentSisteOppfolgingPerAktorId(aktorIder: List<String>): Map<String, SisteOppfolgingForOpensearch> {
        val unikeAktorIder = aktorIder.distinct()

        if (unikeAktorIder.isEmpty()) return emptyMap()

        val parametre = mapOf("aktorIder" to unikeAktorIder)
        val aktiviteterPerAktor = namedDb.query(
            """
                SELECT ${SISTE_OPPFOLGING_HENDELSE_AKTIVITET.AKTOR_ID},
                       ${SISTE_OPPFOLGING_HENDELSE_AKTIVITET.AKTIVITET_ID},
                       ${SISTE_OPPFOLGING_HENDELSE_AKTIVITET.TIDSPUNKT},
                       ${SISTE_OPPFOLGING_HENDELSE_AKTIVITET.HENDELSES_TYPE}
                FROM ${SISTE_OPPFOLGING_HENDELSE_AKTIVITET.TABLE_NAME}
                WHERE ${SISTE_OPPFOLGING_HENDELSE_AKTIVITET.AKTOR_ID} IN (:aktorIder) 
            """.trimIndent(),
            parametre,
        ) { rs, _ ->
            AktivitetRad(
                aktorId = rs.getString(SISTE_OPPFOLGING_HENDELSE_AKTIVITET.AKTOR_ID),
                id = rs.getString(SISTE_OPPFOLGING_HENDELSE_AKTIVITET.AKTIVITET_ID),
                tidspunkt = rs.getString(SISTE_OPPFOLGING_HENDELSE_AKTIVITET.TIDSPUNKT),
                hendelsesType = rs.getString(SISTE_OPPFOLGING_HENDELSE_AKTIVITET.HENDELSES_TYPE),
            )
        }.groupBy { it.aktorId }

        val dialogerPerAktor = namedDb.query(
            """
                SELECT ${SISTE_OPPFOLGING_HENDELSE_DIALOG.AKTOR_ID},
                       ${SISTE_OPPFOLGING_HENDELSE_DIALOG.VEILEDER_DIALOG_ID},
                       ${SISTE_OPPFOLGING_HENDELSE_DIALOG.VEILEDER_DIALOG_TIDSPUNKT},
                       ${SISTE_OPPFOLGING_HENDELSE_DIALOG.BRUKER_DIALOG_ID},
                       ${SISTE_OPPFOLGING_HENDELSE_DIALOG.BRUKER_DIALOG_TIDSPUNKT}
                FROM ${SISTE_OPPFOLGING_HENDELSE_DIALOG.TABLE_NAME}
                WHERE ${SISTE_OPPFOLGING_HENDELSE_DIALOG.AKTOR_ID} IN (:aktorIder)
            """.trimIndent(),
            parametre,
        ) { rs, _ ->
            DialogRad(
                aktorId = rs.getString(SISTE_OPPFOLGING_HENDELSE_DIALOG.AKTOR_ID),
                veilederDialogId = rs.getString(SISTE_OPPFOLGING_HENDELSE_DIALOG.VEILEDER_DIALOG_ID),
                veilederDialogTidspunkt = rs.getString(SISTE_OPPFOLGING_HENDELSE_DIALOG.VEILEDER_DIALOG_TIDSPUNKT),
                brukerDialogId = rs.getString(SISTE_OPPFOLGING_HENDELSE_DIALOG.BRUKER_DIALOG_ID),
                brukerDialogTidspunkt = rs.getString(SISTE_OPPFOLGING_HENDELSE_DIALOG.BRUKER_DIALOG_TIDSPUNKT),
            )
        }.associateBy { it.aktorId }

        return unikeAktorIder.mapNotNull { aktorId ->
            val aktivitetstyper = aktiviteterPerAktor[aktorId].orEmpty().associateBy { it.hendelsesType }
            val dialog = dialogerPerAktor[aktorId]?.toDialog()
            val sisteOppfolging = SisteOppfolging(
                samtalereferat = aktivitetstyper["sisteSamtalereferat"]?.toReferanse(),
                mote = aktivitetstyper["sisteGjennomforteMote"]?.toReferanse(),
                dialog = dialog,
            ).takeIf {
                it.samtalereferat != null || it.mote != null || it.dialog != null
            }
            val nesteMote = aktivitetstyper["nestePlanlagteMote"]?.toReferanse()

            if (sisteOppfolging != null || nesteMote != null) {
                aktorId to SisteOppfolgingForOpensearch(
                    harSisteOppfolging = sisteOppfolging,
                    nesteMote = nesteMote,
                )
            } else {
                null
            }
        }.toMap()
    }

    private fun AktivitetRad.toReferanse() = SisteOppfolgingReferanseForOpensearch(
        id = id,
        tidspunkt = tidspunkt,
    )

    private fun DialogRad.toDialog(): DialogForOpensearch? {
        val sisteMeldingVeileder = dialogReferanse(veilederDialogId, veilederDialogTidspunkt)
        val sisteMeldingBruker = dialogReferanse(brukerDialogId, brukerDialogTidspunkt)
        return DialogForOpensearch(
            sisteMeldingVeileder = sisteMeldingVeileder,
            sisteMeldingBruker = sisteMeldingBruker,
        ).takeIf { sisteMeldingVeileder != null || sisteMeldingBruker != null }
    }

    private fun dialogReferanse(id: String?, tidspunkt: String?): SisteOppfolgingReferanseForOpensearch? =
        if (id != null && tidspunkt != null) {
            SisteOppfolgingReferanseForOpensearch(id = id, tidspunkt = tidspunkt)
        } else {
            null
        }

    private data class AktivitetRad(
        val aktorId: String,
        val id: String,
        val tidspunkt: String,
        val hendelsesType: String,
    )

    private data class DialogRad(
        val aktorId: String,
        val veilederDialogId: String?,
        val veilederDialogTidspunkt: String?,
        val brukerDialogId: String?,
        val brukerDialogTidspunkt: String?,
    )
}
