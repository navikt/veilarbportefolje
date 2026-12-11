package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

class SisteDialogMeldingDTO (
    val sisteMeldingVeileder: SisteDialog?,
    val sisteMeldingBruker: SisteDialog?
)

class SisteDialog (
    val tidspunkt: String,
    val id: String,
)
