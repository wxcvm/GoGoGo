package com.laoba.multitool.xposed;

import android.content.Context;
import android.database.Cursor;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.Collections;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 在目标进程里伪造 TYPE_STEP_COUNTER / TYPE_STEP_DETECTOR 回调。
 * 每步的间隔在 [minCadence, maxCadence] 步/分 范围内随机，避免固定节律。
 */
final class StepEmitter {
    private static final Map<SensorEventListener, Emitter> EMITTERS =
            Collections.synchronizedMap(new WeakHashMap<SensorEventListener, Emitter>());
    private static boolean installed = false;

    private StepEmitter() {
    }

    static void install() {
        if (installed) {
            return;
        }
        installed = true;
        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                handleRegistration(param);
            }
        };
        try {
            XposedBridge.hookAllMethods(SensorManager.class, "registerListener", hook);
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
        try {
            Class<?> systemSensorManager = XposedHelpers.findClass("android.hardware.SystemSensorManager", null);
            if (systemSensorManager != null) {
                XposedBridge.hookAllMethods(systemSensorManager, "registerListenerImpl", hook);
            }
        } catch (Throwable ignored) {
        }
        try {
            XposedBridge.hookAllMethods(SensorManager.class, "unregisterListener", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    SensorEventListener listener = findListener(param.args);
                    if (listener != null) {
                        Emitter emitter = EMITTERS.remove(listener);
                        if (emitter != null) {
                            emitter.stop();
                        }
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
    }

    private static void handleRegistration(XC_MethodHook.MethodHookParam param) {
        Sensor sensor = findSensor(param.args);
        SensorEventListener listener = findListener(param.args);
        if (sensor == null || listener == null) {
            return;
        }
        int type = sensor.getType();
        if (type != Sensor.TYPE_STEP_COUNTER && type != Sensor.TYPE_STEP_DETECTOR) {
            return;
        }
        Config config = Config.load();
        if (config == null || !config.enabled) {
            return;
        }
        // 阻止真实传感器注册，改由我们喂事件
        param.setResult(null);
        Emitter emitter = EMITTERS.get(listener);
        if (emitter == null) {
            emitter = new Emitter(listener, sensor, config.minCadence, config.maxCadence);
            EMITTERS.put(listener, emitter);
        }
        emitter.start();
    }

    /** 从本 App 的 ContentProvider 读取配置；取不到就视为未启用（不拦截真实传感器）。 */
    static final class Config {
        boolean enabled;
        int minCadence;
        int maxCadence;
        static long lastLoad = 0;
        static Config cached;

        static synchronized Config load() {
            long now = System.currentTimeMillis();
            if (cached != null && now - lastLoad < 3000) {
                return cached;
            }
            lastLoad = now;
            try {
                Context context = currentApplication();
                if (context == null) {
                    return cached;
                }
                Cursor cursor = context.getContentResolver().query(
                        Uri.parse("content://com.laoba.multitool.stepconfig/config"),
                        null, null, null, null);
                if (cursor != null) {
                    try {
                        if (cursor.moveToFirst()) {
                            Config c = new Config();
                            c.enabled = cursor.getInt(cursor.getColumnIndexOrThrow("enabled")) == 1;
                            c.minCadence = cursor.getInt(cursor.getColumnIndexOrThrow("cadence_min"));
                            c.maxCadence = cursor.getInt(cursor.getColumnIndexOrThrow("cadence_max"));
                            cached = c;
                        }
                    } finally {
                        cursor.close();
                    }
                }
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
            return cached;
        }

        private static Context currentApplication() {
            try {
                Class<?> activityThread = Class.forName("android.app.ActivityThread");
                java.lang.reflect.Method method = activityThread.getDeclaredMethod("currentApplication");
                method.setAccessible(true);
                return (Context) method.invoke(null);
            } catch (Throwable t) {
                return null;
            }
        }
    }

    private static Sensor findSensor(Object[] args) {
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof Sensor) {
                    return (Sensor) arg;
                }
            }
        }
        return null;
    }

    private static SensorEventListener findListener(Object[] args) {
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof SensorEventListener) {
                    return (SensorEventListener) arg;
                }
            }
        }
        return null;
    }

    private static final class Emitter implements Runnable {
        private final SensorEventListener listener;
        private final Sensor sensor;
        private final int minCadence;
        private final int maxCadence;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Random random = new Random();
        private float counter = 0f;
        private boolean stopped = false;

        Emitter(SensorEventListener listener, Sensor sensor, int minCadence, int maxCadence) {
            this.listener = listener;
            this.sensor = sensor;
            this.minCadence = minCadence;
            this.maxCadence = Math.max(minCadence + 1, maxCadence);
        }

        void start() {
            if (stopped) {
                return;
            }
            handler.removeCallbacks(this);
            handler.postDelayed(this, nextDelayMs());
        }

        void stop() {
            stopped = true;
            handler.removeCallbacks(this);
        }

        private long nextDelayMs() {
            int cadence = minCadence + random.nextInt(maxCadence - minCadence + 1);
            long interval = 60000L / cadence;
            return Math.max(200L, interval + random.nextInt(60) - 30);
        }

        @Override
        public void run() {
            if (stopped) {
                return;
            }
            try {
                SensorEvent event = (SensorEvent) XposedHelpers.newInstance(SensorEvent.class, 1);
                float[] values = (float[]) XposedHelpers.getObjectField(event, "values");
                if (sensor.getType() == Sensor.TYPE_STEP_COUNTER) {
                    counter += 1.0f;
                    values[0] = counter;
                } else {
                    values[0] = 1.0f;
                }
                XposedHelpers.setObjectField(event, "sensor", sensor);
                XposedHelpers.setIntField(event, "accuracy", 0);
                XposedHelpers.setLongField(event, "timestamp", System.nanoTime());
                listener.onSensorChanged(event);
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
            if (!stopped) {
                handler.postDelayed(this, nextDelayMs());
            }
        }
    }
}
