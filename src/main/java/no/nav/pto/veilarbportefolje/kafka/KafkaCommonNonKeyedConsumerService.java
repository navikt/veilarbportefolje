package no.nav.pto.veilarbportefolje.kafka;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;

@Slf4j
public abstract class KafkaCommonNonKeyedConsumerService<T> extends KafkaCommonConsumerService<T> {

    @Override
    public void behandleKafkaRecord(ConsumerRecord<String, T> kafkaRecord) {
        loggKafkaRecordInformasjon(kafkaRecord);
        behandleKafkaMeldingLogikk(kafkaRecord.value());
    }

    @Override
    public void behandleKafkaRecordMedLongKey(ConsumerRecord<Long, T> kafkaRecord) {
        loggKafkaRecordInformasjon(kafkaRecord);
        behandleKafkaMeldingLogikk(kafkaRecord.value());
    }

    public void behandleKafkaRecordMedKafkaMetadata(ConsumerRecord<String, T> kafkaRecord) {
        loggKafkaRecordInformasjon(kafkaRecord);

        String recordKey = kafkaRecord.key() == null ? null : kafkaRecord.key();
        KafkaRecordMetadata metadata = new KafkaRecordMetadata(
                kafkaRecord.partition(),
                kafkaRecord.offset(),
                recordKey
        );

        KafkaMeldingMedMetadata<T> melding = new KafkaMeldingMedMetadata<T>(kafkaRecord.value(), metadata);
        //behandleKafkaMeldingMedMetadata(melding);
    }

    //protected abstract void behandleKafkaMeldingMedMetadata(KafkaMeldingMedMetadata<T> kafkaRecord);

    protected abstract void behandleKafkaMeldingLogikk(T kafkaRecordValue);
}
