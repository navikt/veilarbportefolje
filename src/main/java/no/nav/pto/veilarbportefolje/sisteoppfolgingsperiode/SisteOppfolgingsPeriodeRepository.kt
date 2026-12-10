package no.nav.pto.veilarbportefolje.sisteoppfolgingsperiode

import lombok.SneakyThrows
import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.database.PostgresTable
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.Optional
import java.util.UUID

@Repository
class SisteOppfolgingsPeriodeRepository (private val db: JdbcTemplate) {

    fun oppdaterOppfolgingsperiode(startOppfolgingsperiodeDTO: StartOppfolgingsperiodeDTO, kafkaMetadata: KafkaRecordMetadata): Int {
        return db.update(
            """
                INSERT INTO ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.TABLE_NAME}(
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.AKTOR_ID},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.IDENT},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.START_TIDSPUNKT},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_ID},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_NAVN},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.OPPFOLGINGSPERIODE_UUID}, 
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.SISTE_ENDRINGS_TYPE},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.PRODUCER_TIMESTAMP},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_OFFSET},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_KEY},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_PARTITION},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RAD_OPPRETTET},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RAD_OPPDATERT}
        ) 
        VALUES (?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (AKTOR_ID) DO UPDATE 
        SET IDENT = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.IDENT},
            START_TIDSPUNKT = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.START_TIDSPUNKT},
            KONTOR_ID = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_ID},
            KONTOR_NAVN = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_NAVN},
            OPPFOLGINGSPERIODE_UUID = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.OPPFOLGINGSPERIODE_UUID},
            SISTE_ENDRINGS_TYPE = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.SISTE_ENDRINGS_TYPE},
            PRODUCER_TIMESTAMP = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.PRODUCER_TIMESTAMP},
            RECORD_OFFSET = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_OFFSET},
            RECORD_KEY = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_KEY},
            RECORD_PARTITION = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_PARTITION},
            RAD_OPPDATERT = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RAD_OPPDATERT}
        """.trimIndent(),
            startOppfolgingsperiodeDTO.aktorId,
            startOppfolgingsperiodeDTO.ident,
            startOppfolgingsperiodeDTO.startTidspunkt,
            startOppfolgingsperiodeDTO.kontor?.kontorId,
            startOppfolgingsperiodeDTO.kontor?.kontorNavn,
            startOppfolgingsperiodeDTO.oppfolgingsperiodeUuid,
            startOppfolgingsperiodeDTO.sisteEndringsType.name,
            startOppfolgingsperiodeDTO.producerTimestamp,
            kafkaMetadata.offset,
            kafkaMetadata.key,
            kafkaMetadata.partition,
        )
    }

    fun oppdaterOppfolgingsKontor(endreOppfolgingsKontorDTO: EndreOppfolgingsKontorDTO, kafkaMetadata: KafkaRecordMetadata): Int {
        return db.update(
            """
                INSERT INTO ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.TABLE_NAME}(
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.AKTOR_ID},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.IDENT},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.START_TIDSPUNKT},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_ID},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_NAVN},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.OPPFOLGINGSPERIODE_UUID}, 
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.SISTE_ENDRINGS_TYPE},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.PRODUCER_TIMESTAMP},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_OFFSET},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_KEY},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_PARTITION},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RAD_OPPRETTET},
                ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RAD_OPPDATERT}
        ) 
        VALUES (?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (AKTOR_ID) DO UPDATE 
        SET IDENT = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.IDENT},
            START_TIDSPUNKT = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.START_TIDSPUNKT},
            KONTOR_ID = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_ID},
            KONTOR_NAVN = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_NAVN},
            OPPFOLGINGSPERIODE_UUID = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.OPPFOLGINGSPERIODE_UUID},
            SISTE_ENDRINGS_TYPE = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.SISTE_ENDRINGS_TYPE},
            PRODUCER_TIMESTAMP = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.PRODUCER_TIMESTAMP},
            RECORD_OFFSET = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_OFFSET},
            RECORD_KEY = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_KEY},
            RECORD_PARTITION = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RECORD_PARTITION},
            RAD_OPPDATERT = EXCLUDED.${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.RAD_OPPDATERT}
        """.trimIndent(),
            endreOppfolgingsKontorDTO.aktorId,
            endreOppfolgingsKontorDTO.ident,
            endreOppfolgingsKontorDTO.startTidspunkt,
            endreOppfolgingsKontorDTO.kontor.kontorId,
            endreOppfolgingsKontorDTO.kontor.kontorNavn,
            endreOppfolgingsKontorDTO.oppfolgingsperiodeUuid,
            endreOppfolgingsKontorDTO.sisteEndringsType.name,
            endreOppfolgingsKontorDTO.producerTimestamp,
            kafkaMetadata.offset,
            kafkaMetadata.key,
            kafkaMetadata.partition,
        )
    }
    fun hentOppfolgingData(aktoerId: AktorId): Optional<SisteOppfolgingsperiodeData> {
        val oppfolgingsperiode = db.query(
            "SELECT * FROM ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.TABLE_NAME} WHERE ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.AKTOR_ID} = ?",
            RowMapper { rs: ResultSet?, i: Int -> this.mapToBrukerOppdatertInformasjon(rs, i) },
            aktoerId.get()
        ).firstOrNull()
        return Optional.ofNullable(oppfolgingsperiode)
    }

    @SneakyThrows
    private fun mapToBrukerOppdatertInformasjon(rs: ResultSet?, i: Int): SisteOppfolgingsperiodeData? {
        if (rs == null || rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.AKTOR_ID) == null) {
            return null
        }
        return SisteOppfolgingsperiodeData(
            AktorId(rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.AKTOR_ID)),
            Fnr(rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.IDENT)),
            rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_ID),
            rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.KONTOR_NAVN),
            Timestamp.from(Instant.parse(rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.START_TIDSPUNKT))),
            rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.SLUTT_TIDSPUNKT)
                ?.let { Timestamp.from(Instant.parse(it)) },
            UUID.fromString(rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.OPPFOLGINGSPERIODE_UUID)),
            SisteEndringsType.valueOf(rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.SISTE_ENDRINGS_TYPE)),
            Timestamp.from(Instant.parse(rs.getString(PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.PRODUCER_TIMESTAMP)))
        )
    }

    fun slettSisteOppfolgingsPeriode(aktoerId: AktorId) {
        db.update("DELETE FROM ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.TABLE_NAME} WHERE ${PostgresTable.SISTE_OPPFOLGINGSPERIODE_MELDING.AKTOR_ID} = ?", aktoerId.get())
    }
}