package no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode

import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import java.sql.Timestamp
import java.util.UUID

data class SisteOppfolgingsperiodeData (
    val aktorId: AktorId,
    val fnr: Fnr,
    val navKontorId: String?,
    val navKontorNavn: String?,
    val startDato: Timestamp,
    val sluttDato: Timestamp?,
    val oppfolgingsperiodeId: UUID,
    val sisteEndringsType: SisteEndringsType,
    val producerTimestamp: Timestamp,
)