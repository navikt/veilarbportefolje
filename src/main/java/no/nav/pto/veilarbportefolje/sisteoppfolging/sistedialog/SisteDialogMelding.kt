package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

class SisteDialogMelding (
    val sisteMeldingVeileder: SisteDialog?,
    val sisteMeldingBruker: SisteDialog?
)

class SisteDialog (
    val tidspunkt: String,
    val id: String,
)