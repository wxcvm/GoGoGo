package com.laoba.multitool;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Build;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * Read-only hardware capability check. No listener registration, simulated events,
 * external application access, root commands, or network requests.
 */
@RunWith(AndroidJUnit4.class)
public class StepSensorCapabilityTest {
    private static final String TAG = "StepSensorCapability";

    @Test
    public void inspectOptionalStepSensors() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SensorManager manager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        assertNotNull("Sensor service unavailable", manager);
        Log.i(TAG, "Android API " + Build.VERSION.SDK_INT);
        inspect(manager, Sensor.TYPE_STEP_COUNTER, "STEP_COUNTER");
        inspect(manager, Sensor.TYPE_STEP_DETECTOR, "STEP_DETECTOR");
    }

    private static void inspect(SensorManager manager, int type, String label) {
        Sensor sensor = manager.getDefaultSensor(type);
        if (sensor == null) {
            // These are optional hardware features; absence is not a test failure.
            Log.i(TAG, label + ": unavailable");
            return;
        }
        assertEquals(label + ": unexpected sensor type", type, sensor.getType());
        Log.i(TAG, label + ": available; reportingMode=" + sensor.getReportingMode());
    }
}
