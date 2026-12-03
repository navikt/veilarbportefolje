package no.nav.pto.veilarbportefolje.kafka

import lombok.extern.slf4j.Slf4j
import org.apache.kafka.clients.consumer.ConsumerRecord

@Slf4j
abstract class KafkaRecordConsumerService<T> : KafkaCommonConsumerService<T>() {

    @Override
    public override fun behandleKafkaRecord(kafkaRecord: ConsumerRecord<String?, T?>) {
        loggKafkaRecordInformasjon(kafkaRecord)
        behandleKafkaMeldingMedMetadata(kafkaRecord.value() as T, KafkaRecordMetadata(kafkaRecord.partition(), kafkaRecord.offset(), kafkaRecord.key()?.toString()))
    }

    @Override
    public override fun behandleKafkaRecordMedLongKey(kafkaRecord: ConsumerRecord<Long?, T?>) {
        loggKafkaRecordInformasjon(kafkaRecord)
        behandleKafkaMeldingMedMetadata(kafkaRecord.value() as T, KafkaRecordMetadata(kafkaRecord.partition(), kafkaRecord.offset(), kafkaRecord.key()?.toString()))
    }

    /*public override fun behandleKafkaRecord(kafkaRecord: ConsumerRecord<String, T>) {
        loggKafkaRecordInformasjon(kafkaRecord)

        val metadata = KafkaRecordMetadata(
            kafkaRecord.partition(),
            kafkaRecord.offset(),
            if (kafkaRecord.key() == null) null else kafkaRecord.key().toString()
        )

        val melding = KafkaMeldingMedMetadata<T>(kafkaRecord.value(), metadata)
     //   behandleKafkaMeldingMedMetadata(melding)
    }*/

    //protected abstract void behandleKafkaMeldingMedMetadata(KafkaMeldingMedMetadata<T> kafkaRecord);
    //protected abstract fun behandleKafkaMeldingLogikk(kafkaRecordValue: ConsumerRecord<String?, T?>)
    protected abstract fun behandleKafkaMeldingMedMetadata(kafkaRecord: T, kafkaRecordMetadata: KafkaRecordMetadata)
}