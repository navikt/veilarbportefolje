package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

class SisteDialogMeldingDTO (
    val sisteMeldingVeileder: DialogReferenseDTO?,
    val sisteMeldingBruker: DialogReferenseDTO?
)

class DialogReferenseDTO (
    val tidspunkt: String,
    val dialogId: Long,
)