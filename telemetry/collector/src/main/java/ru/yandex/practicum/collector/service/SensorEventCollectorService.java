package ru.yandex.practicum.collector.service;

import org.springframework.stereotype.Service;
import ru.yandex.practicum.collector.kafka.KafkaClient;
import ru.yandex.practicum.collector.kafka.Topics;
import ru.yandex.practicum.collector.model.event.SwitchSensorEvent;
import ru.yandex.practicum.collector.model.event.sensor.*;
import ru.yandex.practicum.collector.model.event.sensor.SensorEvent;
import ru.yandex.practicum.kafka.telemetry.event.*;

import java.time.Instant;

@Service
public class SensorEventCollectorService extends CollectorService<SensorEvent> {

    public SensorEventCollectorService(KafkaClient kafkaClient) {
        super(kafkaClient);
    }

    @Override
    public void sendMessage(SensorEvent event) {
        validateOrThrowIllegalArgumentException(event != null, "Событие датчика не может быть null");
        validateOrThrowIllegalArgumentException(validateNotBlank(event.getId()), "id датчика не может быть пустым");
        validateOrThrowIllegalArgumentException(validateNotBlank(event.getHubId()), "hubId не может быть пустым");

        Instant timestamp = event.getTimestamp() != null ? event.getTimestamp() : Instant.now();

        SensorEventAvro avro = SensorEventAvro.newBuilder()
                .setId(event.getId())
                .setHubId(event.getHubId())
                .setTimestamp(timestamp)
                .setPayload(toPayload(event, timestamp))
                .build();

        send(Topics.TELEMETRY_SENSORS_V1, event.getHubId(), timestamp, avro);
    }

    private Object toPayload(SensorEvent event, Instant timestamp) {
        return switch (event) {
            case ClimateSensorEvent e -> {
                validateRequiredValue(e.getTemperatureC(), "temperatureC");
                validateRequiredValue(e.getHumidity(), "humidity");
                validateRequiredValue(e.getCo2Level(), "co2Level");
                yield ClimateSensorAvro.newBuilder()
                        .setTemperatureC(e.getTemperatureC())
                        .setHumidity(e.getHumidity())
                        .setCo2Level(e.getCo2Level())
                        .build();
            }
            case LightSensorEvent e -> LightSensorAvro.newBuilder()
                    .setLinkQuality(e.getLinkQuality() != null ? e.getLinkQuality() : 0)
                    .setLuminosity(e.getLuminosity() != null ? e.getLuminosity() : 0)
                    .build();
            case MotionSensorEvent e -> {
                validateRequiredValue(e.getLinkQuality(), "linkQuality");
                validateRequiredValue(e.getMotion(), "motion");
                validateRequiredValue(e.getVoltage(), "voltage");
                yield MotionSensorAvro.newBuilder()
                        .setLinkQuality(e.getLinkQuality())
                        .setMotion(e.getMotion())
                        .setVoltage(e.getVoltage())
                        .build();
            }
            case SwitchSensorEvent e -> {
                validateRequiredValue(e.getState(), "state");
                yield SwitchSensorAvro.newBuilder()
                        .setState(e.getState())
                        .build();
            }
            case TemperatureSensorEvent e -> {
                validateRequiredValue(e.getTemperatureC(), "temperatureC");
                validateRequiredValue(e.getTemperatureF(), "temperatureF");
                yield TemperatureSensorAvro.newBuilder()
                        .setId(e.getId())
                        .setHubId(e.getHubId())
                        .setTimestamp(timestamp)
                        .setTemperatureC(e.getTemperatureC())
                        .setTemperatureF(e.getTemperatureF())
                        .build();
            }
            default -> throw new IllegalArgumentException(
                    "Неподдерживаемый тип события датчика: " + event.getClass().getSimpleName());
        };
    }

    private static void validateRequiredValue(Object value, String field) {
        validateOrThrowIllegalArgumentException(value != null, "Поле " + field + " обязательно");
    }

    private static boolean validateNotBlank(String s) {
        return s != null && !s.isBlank();
    }
}
