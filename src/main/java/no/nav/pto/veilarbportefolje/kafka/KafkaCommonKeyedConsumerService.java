package no.nav.pto.veilarbportefolje.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;

public abstract class KafkaCommonKeyedConsumerService<T> extends KafkaCommonConsumerService<T> {

    @Override
    public void behandleKafkaRecord(ConsumerRecord<String, T> kafkaRecord) {
        loggKafkaRecordInformasjon(kafkaRecord);
        behandleKafkaRecordLogikk(kafkaRecord.value(), kafkaRecord.key());
    }

    @Override
    public void behandleKafkaRecordMedLongKey(ConsumerRecord<Long, T> kafkaRecord) {
        loggKafkaRecordInformasjon(kafkaRecord);
        behandleKafkaRecordLogikk(kafkaRecord.value(), kafkaRecord.key().toString());
    }

    protected abstract void behandleKafkaRecordLogikk(T kafkaRecordValue, String kafkaKey);
}
