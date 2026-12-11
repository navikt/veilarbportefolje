package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

class SisteAktivitetMeldingDTO (
    val sisteSamtalereferat: AktivitetReferenseDTO?,
    val sisteGjennomforteMote: AktivitetReferenseDTO?,
    val nestePlanlagteMote: AktivitetReferenseDTO?,
)

class AktivitetReferenseDTO (
    val tidspunkt: String,
    val id: String,
)
