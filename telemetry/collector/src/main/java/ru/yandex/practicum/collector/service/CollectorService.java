package ru.yandex.practicum.collector.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.clients.producer.ProducerRecord;
import ru.yandex.practicum.collector.kafka.KafkaClient;
import ru.yandex.practicum.collector.kafka.Topics;
import ru.yandex.practicum.collector.model.event.Event;

import java.time.Instant;

@Slf4j
public abstract class CollectorService<T extends Event> {

    protected final KafkaClient kafkaClient;

    protected CollectorService(KafkaClient kafkaClient) {
        this.kafkaClient = kafkaClient;
    }

    public abstract void sendMessage(T event);


    protected void send(Topics topic, String key, Instant timestamp, SpecificRecordBase value) {
        ProducerRecord<String, SpecificRecordBase> record =
                new ProducerRecord<>(topic.topic, null, timestamp.toEpochMilli(), key, value);

        kafkaClient.getProducer().send(record, (metadata, exception) -> {
            if (exception != null) {
                log.error("Не удалось отправить сообщение в топик {} (key={})", topic.topic, key, exception);
            } else {
                log.debug("Сообщение отправлено: topic={}, partition={}, offset={}",
                        metadata.topic(), metadata.partition(), metadata.offset());
            }
        });
    }

    protected static void validateOrThrowIllegalArgumentException(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
