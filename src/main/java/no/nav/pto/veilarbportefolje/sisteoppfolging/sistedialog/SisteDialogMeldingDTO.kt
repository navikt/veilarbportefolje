package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

class SisteDialogMeldingDTO (
    val sisteMeldingVeileder: DialogHendelseDTO?,
    val sisteMeldingBruker: DialogHendelseDTO?
)

class DialogHendelseDTO (
    val tidspunkt: String,
    val id: String,
)
