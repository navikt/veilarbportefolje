package no.nav.pto.veilarbportefolje.sisteaktivitet

import java.time.Instant

class SisteAktivitetMelding (
    val id: Long, //aktor-id
    val tidspunkt: Instant,
    val type: MoteEllerSamtalereferatType,
)

enum class MoteEllerSamtalereferatType {
    MOTE,
    SAMTALEREFERAT,
}