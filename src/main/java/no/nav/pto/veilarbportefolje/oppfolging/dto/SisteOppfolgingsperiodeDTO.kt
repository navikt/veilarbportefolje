package no.nav.pto.veilarbportefolje.oppfolging.dto

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import java.time.ZonedDateTime
import java.util.UUID

data class KontorDto(
    val kontorNavn: String,
    val kontorId: String,
)

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "sisteEndringsType", visible = true)
@JsonSubTypes(
    JsonSubTypes.Type(value = StartOppfolgingsperiodeDTO::class, name = "OPPFOLGING_STARTET"),
    JsonSubTypes.Type(value = OppfolgingsKontorEndretDTO::class, name = "ARBEIDSOPPFOLGINGSKONTOR_ENDRET"),
    JsonSubTypes.Type(value = AvsluttetOppfolgingsperiodeDTO::class, name = "OPPFOLGING_AVSLUTTET")
)
abstract class SisteOppfolgingsperiodeDTO (
    val oppfolgingsperiodeUuid: UUID,
    val sisteEndringsType: SisteEndringsType,
    val aktorId: String,
    val ident: String,
    val startTidspunkt: ZonedDateTime,
    open val sluttTidspunkt: ZonedDateTime? = null,
    open val kontor: KontorDto? = null,
    val producerTimestamp: ZonedDateTime = ZonedDateTime.now()
)

class StartOppfolgingsperiodeDTO(
    oppfolgingsperiodeUuid: UUID,
    sisteEndringsType: SisteEndringsType = SisteEndringsType.OPPFOLGING_STARTET,
    aktorId: String,
    ident: String,
    startTidspunkt: ZonedDateTime,
    override val sluttTidspunkt: ZonedDateTime? = null,
    override val kontor: KontorDto?,
    producerTimestamp: ZonedDateTime = ZonedDateTime.now(),
) : SisteOppfolgingsperiodeDTO(
    oppfolgingsperiodeUuid, sisteEndringsType, aktorId, ident, startTidspunkt, sluttTidspunkt, kontor, producerTimestamp,
)

class OppfolgingsKontorEndretDTO(
    oppfolgingsperiodeUuid: UUID,
    sisteEndringsType: SisteEndringsType = SisteEndringsType.ARBEIDSOPPFOLGINGSKONTOR_ENDRET,
    aktorId: String,
    ident: String,
    startTidspunkt: ZonedDateTime,
    override val sluttTidspunkt: ZonedDateTime? = null,
    override val kontor: KontorDto,
    producerTimestamp: ZonedDateTime = ZonedDateTime.now(),
) : SisteOppfolgingsperiodeDTO(
    oppfolgingsperiodeUuid, sisteEndringsType, aktorId, ident, startTidspunkt, sluttTidspunkt, kontor, producerTimestamp,
)

class AvsluttetOppfolgingsperiodeDTO(
    oppfolgingsperiodeUuid: UUID,
    sisteEndringsType: SisteEndringsType = SisteEndringsType.OPPFOLGING_AVSLUTTET,
    aktorId: String,
    ident: String,
    startTidspunkt: ZonedDateTime,
    override val sluttTidspunkt: ZonedDateTime,
    override val kontor: KontorDto? = null,
    producerTimestamp: ZonedDateTime = ZonedDateTime.now(),
) : SisteOppfolgingsperiodeDTO(
    oppfolgingsperiodeUuid, sisteEndringsType, aktorId, ident, startTidspunkt, sluttTidspunkt, kontor, producerTimestamp,
)