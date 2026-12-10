package no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import java.time.ZonedDateTime

data class KontorDto(
    val kontorNavn: String,
    val kontorId: String,
)

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "sisteEndringsType", visible = true)
@JsonSubTypes(
    JsonSubTypes.Type(value = StartOppfolgingsperiodeDTO::class, name = "OPPFOLGING_STARTET"),
    JsonSubTypes.Type(value = EndreOppfolgingsKontorDTO::class, name = "ARBEIDSOPPFOLGINGSKONTOR_ENDRET"),
    JsonSubTypes.Type(value = AvsluttetOppfolgingsperiodeDTO::class, name = "OPPFOLGING_AVSLUTTET")
)
abstract class SisteOppfolgingsPeriodeDTO (
    val oppfolgingsperiodeUuid: String,
    val sisteEndringsType: SisteEndringsType,
    val aktorId: String,
    val ident: String,
    val startTidspunkt: String,
    open val sluttTidspunkt: String? = null,
    open val kontor: KontorDto? = null,
    val producerTimestamp: String = ZonedDateTime.now().toString()
)

class StartOppfolgingsperiodeDTO(
    oppfolgingsperiodeUuid: String,
    sisteEndringsType: SisteEndringsType = SisteEndringsType.OPPFOLGING_STARTET,
    aktorId: String,
    ident: String,
    startTidspunkt: String,
    override val sluttTidspunkt: String? = null,
    override val kontor: KontorDto?,
    producerTimestamp: String = ZonedDateTime.now().toString(),
) : SisteOppfolgingsPeriodeDTO(
    oppfolgingsperiodeUuid, sisteEndringsType, aktorId, ident, startTidspunkt, sluttTidspunkt, kontor, producerTimestamp,
)

class EndreOppfolgingsKontorDTO(
    oppfolgingsperiodeUuid: String,
    sisteEndringsType: SisteEndringsType = SisteEndringsType.ARBEIDSOPPFOLGINGSKONTOR_ENDRET,
    aktorId: String,
    ident: String,
    startTidspunkt: String,
    override val sluttTidspunkt: String? = null,
    override val kontor: KontorDto,
    producerTimestamp: String = ZonedDateTime.now().toString(),
) : SisteOppfolgingsPeriodeDTO(
    oppfolgingsperiodeUuid, sisteEndringsType, aktorId, ident, startTidspunkt, sluttTidspunkt, kontor, producerTimestamp,
)

class AvsluttetOppfolgingsperiodeDTO(
    oppfolgingsperiodeUuid: String,
    sisteEndringsType: SisteEndringsType = SisteEndringsType.OPPFOLGING_AVSLUTTET,
    aktorId: String,
    ident: String,
    startTidspunkt: String,
    override val sluttTidspunkt: String,
    override val kontor: KontorDto? = null,
    producerTimestamp: String = ZonedDateTime.now().toString(),
) : SisteOppfolgingsPeriodeDTO(
    oppfolgingsperiodeUuid, sisteEndringsType, aktorId, ident, startTidspunkt, sluttTidspunkt, kontor, producerTimestamp,
)