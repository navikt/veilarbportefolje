package no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet

class SisteAktivitetMeldingDTO (
    val sisteSamtalereferat: AKtivitetHendelseDTO?,
    val sisteGjennomforteMote: AKtivitetHendelseDTO?,
    val nestePlanlagteMote: AKtivitetHendelseDTO?,
)

class AKtivitetHendelseDTO (
    val tidspunkt: String,
    val id: String,
)
