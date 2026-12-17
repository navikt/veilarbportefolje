package no.nav.pto.veilarbportefolje.domene.frontendmodell

data class SisteOppfolgingFrontendModell (
    val harSisteOppfolging: SisteOppfolgingData? = null,
    val nesteMote: SisteOppfolgingReferanse? = null
)

data class SisteOppfolgingData (
    val samtalereferat: SisteOppfolgingReferanse? = null,
    val mote: SisteOppfolgingReferanse? = null,
    val dialog: SisteDialog? = null
)
    
data class SisteOppfolgingReferanse (
    val id: String? = null,
    val tidspunkt: String? = null
)

data class SisteDialog (
    val sisteMeldingVeileder: SisteOppfolgingReferanse? = null,
    val sisteMeldingBruker: SisteOppfolgingReferanse? = null
)
