package no.nav.pto.veilarbportefolje.domene

import java.time.LocalDate

data class SisteOppfolging(
    val sisteMoteGjennomfort: LocalDate? = null,
    val motereferat: LocalDate? = null,
    val nesteMotePlanlagt: LocalDate? = null,
    val sisteMeldingVeileder: LocalDate? = null,
    val sisteMeldingBruker: LocalDate? = null,
)