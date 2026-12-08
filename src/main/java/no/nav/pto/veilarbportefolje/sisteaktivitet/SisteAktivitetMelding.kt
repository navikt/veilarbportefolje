package no.nav.pto.veilarbportefolje.sisteaktivitet

class SisteOppfolgingsAktivitetMelding (
    val sisteSamtalereferat: SisteAktivitet,
    val sisteGjennomforteMote: SisteAktivitet,
    val nestePlanlagteMote: SisteAktivitet,
)

class SisteAktivitet (
    val tidspunkt: String,
    val id: String,
)

