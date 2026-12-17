package no.nav.pto.veilarbportefolje.kafka

import lombok.extern.slf4j.Slf4j
import no.nav.pto.veilarbportefolje.kafka.SecureLog.secureLog
import org.apache.kafka.clients.consumer.ConsumerRecord
import no.nav.pto.veilarbportefolje.util.TeamLogsWrapper

object SecureLog {
    @JvmField
    val secureLog = TeamLogsWrapper()
}

@Slf4j
abstract class KafkaRecordConsumerService<T> : KafkaCommonConsumerService<T>() {

    @Override
    public override fun behandleKafkaRecord(kafkaRecord: ConsumerRecord<String, T>) {
        loggKafkaRecordInformasjon(kafkaRecord)
        behandleKafkaMeldingMedMetadata(kafkaRecord.value(), KafkaRecordMetadata(kafkaRecord.partition(), kafkaRecord.offset(), kafkaRecord.key()))
    }

    @Override
    public override fun behandleKafkaRecordMedLongKey(kafkaRecord: ConsumerRecord<Long, T>) {
        loggKafkaRecordMetadata(kafkaRecord)
        behandleKafkaMeldingMedMetadata(kafkaRecord.value(), KafkaRecordMetadata(kafkaRecord.partition(), kafkaRecord.offset(), kafkaRecord.key().toString()))
    }

    protected abstract fun behandleKafkaMeldingMedMetadata(kafkaRecordValue: T?, kafkaRecordMetadata: KafkaRecordMetadata)

    public fun loggKafkaRecordMetadata(kafkaRecord: ConsumerRecord<Long, T>) {
        //midlertidlig løsning for å logge kafka-record metadata til secure-logg.
        if(kafkaRecord.topic() == KafkaConfigCommon.Topic.SISTE_OPPFOLGINGS_PERIODE_V3.topicName) {
            secureLog.info(
                "Behandler siste-oppfølgingsperiode-kafka-melding med key: {} og offset: {}, og partition: {} på topic {}",
                kafkaRecord.key(),
                kafkaRecord.offset(),
                kafkaRecord.partition(),
                kafkaRecord.topic()
            )
        } else {
            loggKafkaRecordInformasjon(kafkaRecord)
        }
    }
}