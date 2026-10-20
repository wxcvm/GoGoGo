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

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * LSPosed 模块：向被勾选的目标应用注入计步传感器事件（步频在设定范围内随机）。
 * 配置由 App 内“步数模拟(LSPosed)”页面保存，通过 StepConfigProvider 读取。
 */
public class StepSimModule implements IXposedHookLoadPackage {
    private static final String CONFIG_URI = "content://com.laoba.multitool.stepconfig";
    private static final Map<SensorEventListener, StepProxy> PROXIES = new ConcurrentHashMap<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null || lpparam.packageName == null || lpparam.classLoader == null) {
            return;
        }
        if ("android".equals(lpparam.packageName)
                || "com.laoba.multitool".equals(lpparam.packageName)) {
            return;
        }
        int[] config = readConfig();
        if (config == null || config[0] == 0) {
            XposedBridge.log("GoGoGo StepSim: disabled for " + lpparam.packageName);
            return;
        }
        final int minCadence = Math.max(30, config[1]);
        final int maxCadence = Math.max(minCadence + 1, config[2]);
        try {
            Class<?> sm = XposedHelpers.findClass("android.hardware.SensorManager", lpparam.classLoader);
            Class<?> listener = XposedHelpers.findClass("android.hardware.SensorEventListener", lpparam.classLoader);
            Class<?> sensor = XposedHelpers.findClass("android.hardware.Sensor", lpparam.classLoader);
            Class<?> handler = XposedHelpers.findClass("android.os.Handler", lpparam.classLoader);
            XposedBridge.log("GoGoGo StepSim hooked: " + lpparam.packageName
                    + " cadence=" + minCadence + "~" + maxCadence);
            XposedHelpers.findAndHookMethod(sm, "registerListener", listener, sensor, int.class,
                    new RegisterHook(minCadence, maxCadence));
            XposedHelpers.findAndHookMethod(sm, "registerListener", listener, sensor, int.class, int.class,
                    new RegisterHook(minCadence, maxCadence));
            XposedHelpers.findAndHookMethod(sm, "registerListener", listener, sensor, int.class, handler,
                    new RegisterHook(minCadence, maxCadence));
            XposedHelpers.findAndHookMethod(sm, "unregisterListener", listener, new UnregisterHook());
            XposedHelpers.findAndHookMethod(sm, "unregisterListener", listener, sensor, new UnregisterHook());
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
    }

    /** @return [enabled, cadenceMin, cadenceMax]，读取失败返回 null */
    private static int[] readConfig() {
        int[] cfg = null;
        try {
            Class<?> helper = Class.forName("de.robv.android.xposed.AndroidAppHelper");
            Object app = helper.getMethod("currentApplication").invoke(null);
            if (app instanceof Context) {
                Cursor cursor = ((Context) app).getContentResolver().query(
                        Uri.parse(CONFIG_URI), null, null, null, null);
                if (cursor != null) {
                    try {
                        if (cursor.moveToFirst()) {
                            cfg = new int[]{cursor.getInt(0), cursor.getInt(1), cursor.getInt(2)};
                        }
                    } finally {
                        cursor.close();
                    }
                }
            }
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
        if (cfg != null) {
            return cfg;
        }
        // 备用：直接读模块 App 的 SharedPreferences（部分 ROM 上 ContentProvider 查询可能失败）
        try {
            XSharedPreferences sp = new XSharedPreferences("com.laoba.multitool", "step_sim");
            sp.reload();
            int enabled = sp.getBoolean("enabled", false) ? 1 : 0;
            int min = sp.getInt("cadence_min", 100);
            int max = sp.getInt("cadence_max", 180);
            return new int[]{enabled, min, max};
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static class RegisterHook extends XC_MethodHook {
        private final int minCadence;
        private final int maxCadence;

        RegisterHook(int minCadence, int maxCadence) {
            this.minCadence = minCadence;
            this.maxCadence = maxCadence;
        }

        @Override
        protected void beforeHookedMethod(MethodHookParam param) {
            try {
                Object listenerObj = param.args[0];
                Object sensorObj = param.args[1];
                if (!(listenerObj instanceof SensorEventListener) || !(sensorObj instanceof Sensor)) {
                    return;
                }
                Sensor sensor = (Sensor) sensorObj;
                int type = sensor.getType();
                if (type != Sensor.TYPE_STEP_COUNTER && type != Sensor.TYPE_STEP_DETECTOR) {
                    return;
                }
                SensorEventListener original = (SensorEventListener) listenerObj;
                StepProxy proxy = PROXIES.get(original);
                if (proxy == null || proxy.type != type) {
                    proxy = new StepProxy(sensor, original, type, minCadence, maxCadence);
                    PROXIES.put(original, proxy);
                }
                param.args[0] = proxy;
                proxy.start();
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        }
    }

    private static class UnregisterHook extends XC_MethodHook {
        @Override
        protected void beforeHookedMethod(MethodHookParam param) {
            try {
                Object listenerObj = param.args[0];
                StepProxy proxy = PROXIES.remove(listenerObj);
                if (proxy != null) {
                    proxy.stop();
                    param.args[0] = proxy;
                }
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        }
    }

    /** 拦截真实步传感器事件，改为按随机步频推送假的 SensorEvent */
    private static class StepProxy implements SensorEventListener {
        private final Sensor sensor;
        private final SensorEventListener target;
        private final int type;
        private final int minCadence;
        private final int maxCadence;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Random random = new Random();
        private volatile boolean running = false;
        private long steps = 0;
        private final float baseCount = 8000 + new Random().nextInt(4000);

        StepProxy(Sensor sensor, SensorEventListener target, int type, int minCadence, int maxCadence) {
            this.sensor = sensor;
            this.target = target;
            this.type = type;
            this.minCadence = minCadence;
            this.maxCadence = maxCadence;
        }

        private long nextIntervalMs() {
            int cadence = minCadence + random.nextInt(Math.max(1, maxCadence - minCadence + 1));
            return Math.max(40L, 60000L / cadence);
        }

        void start() {
            if (running) {
                return;
            }
            running = true;
            handler.postDelayed(tick, nextIntervalMs());
        }

        void stop() {
            running = false;
            try {
                handler.removeCallbacks(tick);
            } catch (Throwable ignored) {
            }
        }

        private final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (!running) {
                    return;
                }
                steps++;
                deliver();
                if (running) {
                    handler.postDelayed(this, nextIntervalMs());
                }
            }
        };

        private void deliver() {
            try {
                SensorEvent event = createEvent();
                if (event != null) {
                    target.onSensorChanged(event);
                }
            } catch (Throwable t) {
                XposedBridge.log(t);
                stop();
            }
        }

        private SensorEvent createEvent() throws Exception {
            SensorEvent event = (SensorEvent) XposedHelpers.newInstance(SensorEvent.class, 1);
            XposedHelpers.setObjectField(event, "sensor", sensor);
            XposedHelpers.setLongField(event, "timestamp", System.nanoTime());
            XposedHelpers.setIntField(event, "accuracy", 3);
            float[] values = (type == Sensor.TYPE_STEP_COUNTER)
                    ? new float[]{baseCount + (float) steps}
                    : new float[]{1.0f};
            XposedHelpers.setObjectField(event, "values", values);
            return event;
        }

        @Override
        public void onSensorChanged(SensorEvent event) {
            // 真实步数事件忽略，只推送自己生成的
            if (event != null && event.sensor != null && event.sensor.getType() == type) {
                return;
            }
            target.onSensorChanged(event);
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
            target.onAccuracyChanged(sensor, accuracy);
        }
    }
}
