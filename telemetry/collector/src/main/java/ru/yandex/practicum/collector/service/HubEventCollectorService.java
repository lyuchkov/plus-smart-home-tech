package ru.yandex.practicum.collector.service;

import org.springframework.stereotype.Service;
import ru.yandex.practicum.collector.kafka.KafkaClient;
import ru.yandex.practicum.collector.kafka.Topics;
import ru.yandex.practicum.collector.model.DeviceAction;
import ru.yandex.practicum.collector.model.ScenarioCondition;
import ru.yandex.practicum.collector.model.event.DeviceAddedEvent;
import ru.yandex.practicum.collector.model.event.DeviceRemovedEvent;
import ru.yandex.practicum.collector.model.event.HubEvent;
import ru.yandex.practicum.collector.model.event.ScenarioAddedEvent;
import ru.yandex.practicum.collector.model.event.ScenarioRemovedEvent;
import ru.yandex.practicum.collector.model.type.ConditionType;
import ru.yandex.practicum.kafka.telemetry.event.ActionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceActionAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceRemovedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioConditionAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioRemovedEventAvro;

import java.time.Instant;
import java.util.List;

@Service
public class HubEventCollectorService extends CollectorService<HubEvent> {

    public HubEventCollectorService(KafkaClient kafkaClient) {
        super(kafkaClient);
    }

    @Override
    public void sendMessage(HubEvent event) {
        validateOrThrowIllegalArgumentException(event != null, "Событие хаба не может быть null");
        validate(event);

        Instant timestamp = event.getTimestamp() != null ? event.getTimestamp() : Instant.now();

        HubEventAvro avro = HubEventAvro.newBuilder()
                .setHubId(event.getHubId())
                .setTimestamp(timestamp)
                .setPayload(toPayload(event))
                .build();

        send(Topics.TELEMETRY_HUBS_V1, event.getHubId(), timestamp, avro);
    }

    private void validate(HubEvent event) {
        validateOrThrowIllegalArgumentException(notBlank(event.getHubId()), "hubId не может быть пустым");

        switch (event) {
            case DeviceAddedEvent added -> {
                validateOrThrowIllegalArgumentException(notBlank(added.getId()), "id устройства не может быть пустым");
                validateOrThrowIllegalArgumentException(added.getDeviceType() != null, "deviceType обязателен для DEVICE_ADDED");
            }
            case DeviceRemovedEvent removed ->
                    validateOrThrowIllegalArgumentException(notBlank(removed.getId()), "id устройства не может быть пустым");
            case ScenarioAddedEvent scenario -> {
                validateOrThrowIllegalArgumentException(notBlank(scenario.getName()), "name сценария не может быть пустым");
                validateOrThrowIllegalArgumentException(scenario.getConditions() != null && !scenario.getConditions().isEmpty(),
                        "У сценария должно быть хотя бы одно условие");
                validateOrThrowIllegalArgumentException(scenario.getActions() != null && !scenario.getActions().isEmpty(),
                        "У сценария должно быть хотя бы одно действие");
                scenario.getConditions().forEach(c -> {
                    validateOrThrowIllegalArgumentException(c != null && notBlank(c.getSensorId()), "sensorId условия не может быть пустым");
                    validateOrThrowIllegalArgumentException(c.getType() != null, "type условия обязателен");
                    validateOrThrowIllegalArgumentException(c.getOperation() != null, "operation условия обязателен");
                });
                scenario.getActions().forEach(a -> {
                    validateOrThrowIllegalArgumentException(a != null && notBlank(a.getSensorId()), "sensorId действия не может быть пустым");
                    validateOrThrowIllegalArgumentException(a.getType() != null, "type действия обязателен");
                });
            }
            case ScenarioRemovedEvent scenario ->
                    validateOrThrowIllegalArgumentException(notBlank(scenario.getName()), "name сценария не может быть пустым");
            default -> throw new IllegalArgumentException(
                    "Неподдерживаемый тип события хаба: " + event.getClass().getSimpleName());
        }
    }

    private Object toPayload(HubEvent event) {
        return switch (event) {
            case DeviceAddedEvent added -> DeviceAddedEventAvro.newBuilder()
                    .setId(added.getId())
                    .setType(DeviceTypeAvro.valueOf(added.getDeviceType().name()))
                    .build();
            case DeviceRemovedEvent removed -> DeviceRemovedEventAvro.newBuilder()
                    .setId(removed.getId())
                    .build();
            case ScenarioAddedEvent scenario -> ScenarioAddedEventAvro.newBuilder()
                    .setName(scenario.getName())
                    .setConditions(toConditions(scenario.getConditions()))
                    .setActions(toActions(scenario.getActions()))
                    .build();
            case ScenarioRemovedEvent scenario -> ScenarioRemovedEventAvro.newBuilder()
                    .setName(scenario.getName())
                    .build();
            default -> throw new IllegalArgumentException(
                    "Неподдерживаемый тип события хаба: " + event.getClass().getSimpleName());
        };
    }

    private List<ScenarioConditionAvro> toConditions(List<ScenarioCondition> conditions) {
        return conditions.stream()
                .map(c -> ScenarioConditionAvro.newBuilder()
                        .setSensorId(c.getSensorId())
                        .setType(ConditionTypeAvro.valueOf(c.getType().name()))
                        .setOperation(ConditionOperationAvro.valueOf(c.getOperation().name()))
                        .setValue(toConditionValue(c))
                        .build())
                .toList();
    }

    /** MOTION и SWITCH - булевы значения, остальные условия - числовые. */
    private Object toConditionValue(ScenarioCondition condition) {
        Integer value = condition.getValue();
        if (value == null) {
            return null;
        }
        boolean isBoolean = condition.getType() == ConditionType.MOTION
                || condition.getType() == ConditionType.SWITCH;
        return isBoolean ? (Object) (value != 0) : value;
    }

    private List<DeviceActionAvro> toActions(List<DeviceAction> actions) {
        return actions.stream()
                .map(a -> DeviceActionAvro.newBuilder()
                        .setSensorId(a.getSensorId())
                        .setType(ActionTypeAvro.valueOf(a.getType().name()))
                        .setValue(a.getValue())
                        .build())
                .toList();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
