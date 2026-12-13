package ru.yandex.practicum.collector.service;

import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.yandex.practicum.collector.kafka.AvroSerializer;
import ru.yandex.practicum.collector.kafka.KafkaClient;
import ru.yandex.practicum.collector.kafka.Topics;
import ru.yandex.practicum.collector.model.ConditionOperation;
import ru.yandex.practicum.collector.model.DeviceAction;
import ru.yandex.practicum.collector.model.ScenarioCondition;
import ru.yandex.practicum.collector.model.event.DeviceAddedEvent;
import ru.yandex.practicum.collector.model.event.ScenarioAddedEvent;
import ru.yandex.practicum.collector.model.event.SwitchSensorEvent;
import ru.yandex.practicum.collector.model.event.sensor.TemperatureSensorEvent;
import ru.yandex.practicum.collector.model.type.ActionType;
import ru.yandex.practicum.collector.model.type.ConditionType;
import ru.yandex.practicum.collector.model.type.DeviceType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("смок юнит-тесты")
class CollectorServicesSmokeTest {

    private MockProducer<String, SpecificRecordBase> producer;
    private HubEventCollectorService hubService;
    private SensorEventCollectorService sensorService;

    @BeforeEach
    void setUp() {
        producer = new MockProducer<>(true, new StringSerializer(), new AvroSerializer());
        KafkaClient client = () -> producer;
        hubService = new HubEventCollectorService(client);
        sensorService = new SensorEventCollectorService(client);
    }

    @Test
    void deviceAddedIsSentToHubsTopic() {
        DeviceAddedEvent event = new DeviceAddedEvent();
        event.setHubId("hub-1");
        event.setId("sensor-1");
        event.setDeviceType(DeviceType.LIGHT_SENSOR);

        hubService.sendMessage(event);

        assertEquals(1, producer.history().size());
        assertEquals(Topics.TELEMETRY_HUBS_V1.topic, producer.history().getFirst().topic());
        assertEquals("hub-1", producer.history().getFirst().key());
    }

    @Test
    void deviceAddedWithoutDeviceTypeIsRejected() {
        DeviceAddedEvent event = new DeviceAddedEvent();
        event.setHubId("hub-1");
        event.setId("sensor-1");

        assertThrows(IllegalArgumentException.class, () -> hubService.sendMessage(event));
    }

    @Test
    void scenarioAddedIsSerialized() {
        ScenarioAddedEvent event = new ScenarioAddedEvent();
        event.setHubId("hub-1");
        event.setId("scenario-1");
        event.setName("night");
        event.setConditions(List.of(
                new ScenarioCondition("s1", ConditionType.MOTION, ConditionOperation.EQUALS, 1),
                new ScenarioCondition("s2", ConditionType.TEMPERATURE, ConditionOperation.GREATER_THAN, 25)));
        event.setActions(List.of(new DeviceAction("s3", ActionType.ACTIVATE, null)));

        hubService.sendMessage(event);

        assertEquals(1, producer.history().size());
    }

    @Test
    void sensorEventsAreSentToSensorsTopic() {
        TemperatureSensorEvent temperature = new TemperatureSensorEvent();
        temperature.setId("t1");
        temperature.setHubId("hub-1");
        temperature.setTemperatureC(20);
        temperature.setTemperatureF(68);
        sensorService.sendMessage(temperature);

        SwitchSensorEvent sw = new SwitchSensorEvent();
        sw.setId("sw1");
        sw.setHubId("hub-1");
        sw.setState(true);
        sensorService.sendMessage(sw);

        assertEquals(2, producer.history().size());
        assertEquals(Topics.TELEMETRY_SENSORS_V1.topic, producer.history().getFirst().topic());
    }
}
