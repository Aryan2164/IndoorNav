package com.indoornav.ui;

import android.hardware.Sensor;
import org.junit.Test;
import static org.junit.Assert.*;

public class SensorDiagnosticsTest {
    @Test public void onlyStepSensorsRequireActivityRecognition() {
        assertTrue(SensorDiagnosticsActivity.isStepSensor(Sensor.TYPE_STEP_DETECTOR));
        assertTrue(SensorDiagnosticsActivity.isStepSensor(Sensor.TYPE_STEP_COUNTER));
        for (int type : new int[]{Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE,
                Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR}) {
            assertFalse(SensorDiagnosticsActivity.isStepSensor(type));
        }
    }

    @Test public void distinguishesStepEventsFromTheSystemTotal() {
        assertEquals("3 steps detected in diagnostics", SensorDiagnosticsActivity.formatReading(
                Sensor.TYPE_STEP_DETECTOR, new float[]{1}, 3));
        assertEquals("123 steps reported since reboot", SensorDiagnosticsActivity.formatReading(
                Sensor.TYPE_STEP_COUNTER, new float[]{123}, 3));
    }

    @Test public void formatsThreeAxesAndOptionalRotationComponent() {
        assertEquals("x 1.00  y -2.00  z 3.00 m/s²", SensorDiagnosticsActivity.formatReading(
                Sensor.TYPE_ACCELEROMETER, new float[]{1, -2, 3}, 0));
        assertEquals("x 1.00  y 2.00  z 3.00  w 4.00", SensorDiagnosticsActivity.formatReading(
                Sensor.TYPE_ROTATION_VECTOR, new float[]{1, 2, 3, 4, 5}, 0));
    }
}
