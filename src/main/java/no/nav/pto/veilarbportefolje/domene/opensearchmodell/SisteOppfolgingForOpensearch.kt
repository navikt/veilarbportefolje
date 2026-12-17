package no.nav.pto.veilarbportefolje.domene.opensearchmodell

data class SisteOppfolgingForOpensearch(
    val harSisteOppfolging: SisteOppfolging? = null,
    val nesteMote: SisteOppfolgingReferanseForOpensearch? = null
)

data class SisteOppfolging(
    val samtalereferat: SisteOppfolgingReferanseForOpensearch? = null,
    val mote: SisteOppfolgingReferanseForOpensearch? = null,
    val dialog: DialogForOpensearch? = null,
)

data class SisteOppfolgingReferanseForOpensearch(
    val id: String,
    val tidspunkt: String,
)

data class DialogForOpensearch(
    val sisteMeldingVeileder: SisteOppfolgingReferanseForOpensearch? = null,
    val sisteMeldingBruker: SisteOppfolgingReferanseForOpensearch? = null,
)
