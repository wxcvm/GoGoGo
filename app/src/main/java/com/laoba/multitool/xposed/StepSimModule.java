package com.laoba.multitool.xposed;

import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

/**
 * 现代 libxposed API（API 102）步频模拟模块。
 * 拦截目标进程的 SensorManager.registerListener，向 STEP_COUNTER/STEP_DETECTOR
 * 监听器推送按设定范围随机步频的假事件。
 * 配置读取模块 App 的 step_sim SharedPreferences（StepSimActivity 保存）。
 */
public class StepSimModule extends XposedModule {
    private static final String TAG = "StepSim";
    private static final Map<SensorEventListener, StepProxy> PROXIES = new ConcurrentHashMap<>();
    private static boolean sHooked = false;
    private int cadenceMin = 100;
    private int cadenceMax = 180;
    private boolean enabled = false;

    @Override
    public void onPackageLoaded(XposedModuleInterface.PackageLoadedParam param) {
        if (param == null) {
            return;
        }
        String pkg = param.getPackageName();
        if ("com.laoba.multitool".equals(pkg) || "android".equals(pkg)) {
            return;
        }
        if (sHooked) {
            return;
        }
        loadConfig();
        if (!enabled) {
            log(4, TAG, "disabled in " + pkg);
            return;
        }
        try {
            hookRegister("registerListener",
                    SensorEventListener.class, Sensor.class, int.class);
            hookRegister("registerListener",
                    SensorEventListener.class, Sensor.class, int.class, int.class);
            hookRegister("registerListener",
                    SensorEventListener.class, Sensor.class, int.class, Handler.class);
            hookUnregister("unregisterListener", SensorEventListener.class);
            hookUnregister("unregisterListener", SensorEventListener.class, Sensor.class);
            sHooked = true;
            log(4, TAG, "hooked " + pkg + " cadence=" + cadenceMin + "~" + cadenceMax);
        } catch (Throwable t) {
            log(6, TAG, "hook failed in " + pkg, t);
        }
    }

    private void loadConfig() {
        try {
            SharedPreferences sp = getRemotePreferences("step_sim");
            enabled = sp != null && sp.getBoolean("enabled", false);
            if (sp != null) {
                cadenceMin = sp.getInt("cadence_min", 100);
                cadenceMax = sp.getInt("cadence_max", 180);
            }
            if (cadenceMin < 30) cadenceMin = 30;
            if (cadenceMax <= cadenceMin) cadenceMax = cadenceMin + 1;
            if (cadenceMax > 300) cadenceMax = 300;
        } catch (Throwable t) {
            log(6, TAG, "read remote prefs failed", t);
            enabled = false;
        }
    }

    private void hookRegister(String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        final Method method = SensorManager.class.getDeclaredMethod(name, parameterTypes);
        hook(method).intercept(chain -> {
            try {
                Sensor sensor = findArg(chain.getArgs(), Sensor.class);
                SensorEventListener listener = findArg(chain.getArgs(), SensorEventListener.class);
                if (sensor != null && listener != null) {
                    int type = sensor.getType();
                    if (type == Sensor.TYPE_STEP_COUNTER || type == Sensor.TYPE_STEP_DETECTOR) {
                        StepProxy proxy = PROXIES.get(listener);
                        if (proxy == null || proxy.type != type) {
                            proxy = new StepProxy(sensor, listener, type, cadenceMin, cadenceMax);
                            PROXIES.put(listener, proxy);
                        }
                        Object[] newArgs = replaceArg(chain.getArgs(), listener, proxy);
                        Object result = chain.proceed(newArgs);
                        proxy.start();
                        return result;
                    }
                }
            } catch (Throwable t) {
                log(6, TAG, "register intercept error", t);
            }
            return chain.proceed();
        });
    }

    private void hookUnregister(String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        final Method method = SensorManager.class.getDeclaredMethod(name, parameterTypes);
        hook(method).intercept(chain -> {
            try {
                SensorEventListener listener = findArg(chain.getArgs(), SensorEventListener.class);
                if (listener != null) {
                    StepProxy proxy = PROXIES.remove(listener);
                    if (proxy != null) {
                        proxy.stop();
                        Object[] newArgs = replaceArg(chain.getArgs(), listener, proxy);
                        return chain.proceed(newArgs);
                    }
                }
            } catch (Throwable t) {
                log(6, TAG, "unregister intercept error", t);
            }
            return chain.proceed();
        });
    }

    private static <T> T findArg(List<Object> args, Class<T> type) {
        if (args != null) {
            for (Object arg : args) {
                if (type.isInstance(arg)) {
                    return type.cast(arg);
                }
            }
        }
        return null;
    }

    private static Object[] replaceArg(List<Object> args, Object from, Object to) {
        Object[] array = args.toArray();
        for (int i = 0; i < array.length; i++) {
            if (array[i] == from) {
                array[i] = to;
            }
        }
        return array;
    }

    /** 拦截真实计步事件，按随机步频推送伪造的 SensorEvent */
    private static final class StepProxy implements SensorEventListener {
        private final Sensor sensor;
        private final SensorEventListener target;
        private final int type;
        private final int minCadence;
        private final int maxCadence;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Random random = new Random();
        private final float baseCount = 8000 + new Random().nextInt(4000);
        private volatile boolean running = false;
        private long steps = 0;

        StepProxy(Sensor sensor, SensorEventListener target, int type, int minCadence, int maxCadence) {
            this.sensor = sensor;
            this.target = target;
            this.type = type;
            this.minCadence = minCadence;
            this.maxCadence = maxCadence;
        }

        private long nextDelayMs() {
            int cadence = minCadence + random.nextInt(Math.max(1, maxCadence - minCadence + 1));
            return Math.max(40L, 60000L / cadence);
        }

        void start() {
            if (running) {
                return;
            }
            running = true;
            handler.postDelayed(tick, nextDelayMs());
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
                try {
                    SensorEvent event = createEvent();
                    target.onSensorChanged(event);
                } catch (Throwable t) {
                    logStatic("emit step failed: " + t);
                    stop();
                }
                if (running) {
                    handler.postDelayed(this, nextDelayMs());
                }
            }
        };

        private SensorEvent createEvent() throws Exception {
            Constructor<SensorEvent> ctor = SensorEvent.class.getDeclaredConstructor(int.class);
            ctor.setAccessible(true);
            SensorEvent event = ctor.newInstance(1);
            event.sensor = sensor;
            event.timestamp = System.nanoTime();
            event.accuracy = 3;
            event.values[0] = (type == Sensor.TYPE_STEP_COUNTER)
                    ? baseCount + (float) steps
                    : 1.0f;
            return event;
        }

        @Override
        public void onSensorChanged(SensorEvent event) {
            // 真实步传感器事件丢弃，只由我们定时推送
            if (event != null && event.sensor != null && event.sensor.getType() == type) {
                return;
            }
            target.onSensorChanged(event);
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
            target.onAccuracyChanged(sensor, accuracy);
        }

        private static void logStatic(String msg) {
            try {
                android.util.Log.e("StepSim", msg);
            } catch (Throwable ignored) {
            }
        }
    }
}
