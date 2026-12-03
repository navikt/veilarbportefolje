package no.nav.pto.veilarbportefolje.oppfolging

import lombok.RequiredArgsConstructor
import lombok.SneakyThrows
import lombok.extern.slf4j.Slf4j
import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.database.PostgresTable.KAFKA_OPPFOLGINGSPERIODE_MELDING.*
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.oppfolging.dto.OppfolgingsKontorEndretDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.OppfolgingsperiodeDTO
import no.nav.pto.veilarbportefolje.oppfolging.dto.SisteEndringsType
import no.nav.pto.veilarbportefolje.oppfolging.dto.StartOppfolgingsperiodeDTO
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.*

@Slf4j
@Repository
@RequiredArgsConstructor
class OppfolgingsRepository (private val db: JdbcTemplate) {

    fun oppdaterOppfolgingsperiode(oppfolgingsperiodeDTO: StartOppfolgingsperiodeDTO, kafkaMetadata: KafkaRecordMetadata): Int {
        return db.update(
            """
                INSERT INTO $TABLE_NAME(
                $AKTOR_ID,
                $IDENT,
                $START_TIDSPUNKT,
                $KONTOR_ID,
                $KONTOR_NAVN,
                $OPPFOLGINGSPERIODE_UUID, 
                $SISTE_ENDRINGS_TYPE,
                $PRODUCER_TIMESTAMP,
                $RECORD_OFFSET,
                $RECORD_KEY,
                $RECORD_PARTITION,
                $RAD_OPPRETTET,
                $RAD_OPPDATERT
        ) 
        VALUES (?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (AKTOR_ID) DO UPDATE 
        SET IDENT = EXCLUDED.${IDENT},
            START_TIDSPUNKT = EXCLUDED.${START_TIDSPUNKT},
            KONTOR_ID = EXCLUDED.${KONTOR_ID},
            KONTOR_NAVN = EXCLUDED.${KONTOR_NAVN},
            OPPFOLGINGSPERIODE_UUID = EXCLUDED.${OPPFOLGINGSPERIODE_UUID},
            SISTE_ENDRINGS_TYPE = EXCLUDED.${SISTE_ENDRINGS_TYPE},
            PRODUCER_TIMESTAMP = EXCLUDED.${PRODUCER_TIMESTAMP},
            RECORD_OFFSET = EXCLUDED.${RECORD_OFFSET},
            RECORD_KEY = EXCLUDED.${RECORD_KEY},
            RECORD_PARTITION = EXCLUDED.${RECORD_PARTITION},
            RAD_OPPDATERT = EXCLUDED.${RAD_OPPDATERT}
        """.trimIndent(),
            oppfolgingsperiodeDTO.aktorId,
            oppfolgingsperiodeDTO.ident,
            oppfolgingsperiodeDTO.startTidspunkt.toInstant().toString(),
            oppfolgingsperiodeDTO.kontor?.kontorId,
            oppfolgingsperiodeDTO.kontor?.kontorNavn,
            oppfolgingsperiodeDTO.oppfolgingsperiodeUuid,
            oppfolgingsperiodeDTO.sisteEndringsType.name,
            oppfolgingsperiodeDTO.producerTimestamp.toInstant().toString(),
            kafkaMetadata.offset,
            kafkaMetadata.key,
            kafkaMetadata.partition,
        )
    }

    fun oppdaterOppfolgingsKontor(oppfolgingsperiodeDTO: OppfolgingsKontorEndretDTO, kafkaMetadata: KafkaRecordMetadata): Int {
        return db.update(
            """
                INSERT INTO $TABLE_NAME(
                $AKTOR_ID,
                $IDENT,
                $START_TIDSPUNKT,
                $KONTOR_ID,
                $KONTOR_NAVN,
                $OPPFOLGINGSPERIODE_UUID, 
                $SISTE_ENDRINGS_TYPE,
                $PRODUCER_TIMESTAMP,
                $RECORD_OFFSET,
                $RECORD_KEY,
                $RECORD_PARTITION,
                $RAD_OPPRETTET,
                $RAD_OPPDATERT
        ) 
        VALUES (?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (AKTOR_ID) DO UPDATE 
        SET IDENT = EXCLUDED.${IDENT},
            START_TIDSPUNKT = EXCLUDED.${START_TIDSPUNKT},
            KONTOR_ID = EXCLUDED.${KONTOR_ID},
            KONTOR_NAVN = EXCLUDED.${KONTOR_NAVN},
            OPPFOLGINGSPERIODE_UUID = EXCLUDED.${OPPFOLGINGSPERIODE_UUID},
            SISTE_ENDRINGS_TYPE = EXCLUDED.${SISTE_ENDRINGS_TYPE},
            PRODUCER_TIMESTAMP = EXCLUDED.${PRODUCER_TIMESTAMP},
            RECORD_OFFSET = EXCLUDED.${RECORD_OFFSET},
            RECORD_KEY = EXCLUDED.${RECORD_KEY},
            RECORD_PARTITION = EXCLUDED.${RECORD_PARTITION},
            RAD_OPPDATERT = EXCLUDED.${RAD_OPPDATERT}
        """.trimIndent(),
            oppfolgingsperiodeDTO.aktorId,
            oppfolgingsperiodeDTO.ident,
            oppfolgingsperiodeDTO.startTidspunkt.toInstant().toString(),
            oppfolgingsperiodeDTO.kontor.kontorId,
            oppfolgingsperiodeDTO.kontor.kontorNavn,
            oppfolgingsperiodeDTO.oppfolgingsperiodeUuid,
            oppfolgingsperiodeDTO.sisteEndringsType.name,
            oppfolgingsperiodeDTO.producerTimestamp.toInstant().toString(),
            kafkaMetadata.offset,
            kafkaMetadata.key,
            kafkaMetadata.partition,
        )
    }
    fun hentOppfolgingData(aktoerId: AktorId): Optional<OppfolgingsperiodeDTO> {
        val oppfolgingsperiode = db.query(
            "SELECT * FROM $TABLE_NAME WHERE $AKTOR_ID = ?",
            RowMapper { rs: ResultSet?, i: Int -> this.mapToBrukerOppdatertInformasjon(rs, i) },
            aktoerId.get()
        ).firstOrNull()
        return Optional.ofNullable(oppfolgingsperiode)
    }

    @SneakyThrows
    private fun mapToBrukerOppdatertInformasjon(rs: ResultSet?, i: Int): OppfolgingsperiodeDTO? {
        if (rs == null || rs.getString(AKTOR_ID) == null) {
            return null
        }
        return OppfolgingsperiodeDTO(
            AktorId(rs.getString(AKTOR_ID)),
            Fnr(rs.getString(IDENT)),
            rs.getString(KONTOR_ID),
            rs.getString(KONTOR_NAVN),
            Timestamp.from(Instant.parse(rs.getString(START_TIDSPUNKT))),
            rs.getString(SLUTT_TIDSPUNKT)?.let { Timestamp.from(Instant.parse(it)) },
            UUID.fromString(rs.getString(OPPFOLGINGSPERIODE_UUID)),
            SisteEndringsType.valueOf(rs.getString(SISTE_ENDRINGS_TYPE)),
            Timestamp.from(Instant.parse(rs.getString(PRODUCER_TIMESTAMP)))
        )
    }

    fun slettSisteOppfolgingsPeriode(aktoerId: AktorId) {
        db.update("DELETE FROM $TABLE_NAME WHERE $AKTOR_ID = ?", aktoerId.get())
    }
}