package no.nav.pto.veilarbportefolje.cv

import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.database.PostgresTable.BRUKER_REGISTRERT_CV.CV_EKSISTERER
import no.nav.pto.veilarbportefolje.database.PostgresTable.BRUKER_REGISTRERT_CV.FNR
import no.nav.pto.veilarbportefolje.database.PostgresTable.BRUKER_REGISTRERT_CV.TABLE_NAME
import no.nav.pto.veilarbportefolje.util.SingletonPostgresContainer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate

class CVRepositoryV2Test {
    private lateinit var db: JdbcTemplate
    private lateinit var cvRepositoryV2: CVRepositoryV2

    @BeforeEach
    fun setup() {
        db = SingletonPostgresContainer.init().createJdbcTemplate()
        cvRepositoryV2 = CVRepositoryV2(db)
    }

    @Test
    fun skal_teste_om_bruker_CV_eksisterer_i_database() {
        val fnr = Fnr.of("12345678901")

        cvRepositoryV2.upsertCvRegistrert(fnr, null, true)
        assertThat(cvEksisterer(fnr)).isTrue()

        cvRepositoryV2.upsertCvRegistrert(fnr, null, false)
        assertThat(cvEksisterer(fnr)).isFalse()
    }

    @Test
    fun skal_teste_om_bruker_ble_slettet_fra_cv_databasen() {
        val fnr = Fnr.of("12345678901")

        cvRepositoryV2.upsertCvRegistrert(fnr, null, true)
        assertThat(cvEksisterer(fnr)).isTrue()

        assertThat(cvRepositoryV2.slettCvRegistrert(listOf(fnr))).containsExactly(fnr)
        assertThat(cvEksisterer(fnr)).isFalse()
        assertThat(cvRepositoryV2.slettCvRegistrert(listOf(fnr))).isEmpty()
    }

    @Test
    fun skal_slette_cv_paa_alle_fnr_identer() {
        val fnr = Fnr.of("12345678901")
        val historiskFnr = Fnr.of("10987654321")
        val annenBruker = Fnr.of("11111111111")

        cvRepositoryV2.upsertCvRegistrert(fnr, null, true)
        cvRepositoryV2.upsertCvRegistrert(historiskFnr, null, true)
        cvRepositoryV2.upsertCvRegistrert(annenBruker, null, true)

        val slettedeFnr = cvRepositoryV2.slettCvRegistrert(listOf(fnr, historiskFnr))

        assertThat(slettedeFnr).containsExactlyInAnyOrder(fnr, historiskFnr)
        assertThat(cvEksisterer(fnr)).isFalse()
        assertThat(cvEksisterer(historiskFnr)).isFalse()
        assertThat(cvEksisterer(annenBruker)).isTrue()
    }

    private fun cvEksisterer(fnr: Fnr): Boolean =
        db.query(
            "SELECT $CV_EKSISTERER FROM $TABLE_NAME WHERE $FNR = ?",
            { rs, _ -> rs.getBoolean(CV_EKSISTERER) },
            fnr.get()
        ).firstOrNull() ?: false
}
