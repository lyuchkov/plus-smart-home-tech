package ru.yandex.practicum.collector.model.event.sensor;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import ru.yandex.practicum.collector.model.type.SensorEventType;

@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LightSensorEvent extends SensorEvent {

    private Integer linkQuality;

    private Integer luminosity;

    private final SensorEventType type = SensorEventType.LIGHT_SENSOR_EVENT;
}
