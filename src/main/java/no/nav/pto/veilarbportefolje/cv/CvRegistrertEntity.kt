package no.nav.pto.veilarbportefolje.cv

import java.time.LocalDateTime

data class CvRegistrertEntity(
    val fnr: String,
    val cvEksisterer: Boolean,
    val cvSistEndret: LocalDateTime?,
    val sisteMeldingMottatt: LocalDateTime?,
)
