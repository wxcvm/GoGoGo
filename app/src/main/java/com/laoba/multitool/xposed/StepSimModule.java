package com.laoba.multitool.xposed;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.channels.FileLock;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

/**
 * 步数模块 v6（1.12.30）。
 *
 * 与 v5 的差别（v5 失效原因逐条修复）：
 * 1. 状态/锁文件不再写死 /data/data/com.tencent.mm —— 每个目标 App 用自己的私有 files 目录，
 *    微信/支付宝/步道乐跑/健康跑各自的进度互不干扰，非微信目标不再因为跨 UID 写文件失败而静默不涨。
 * 2. registerListener 四个重载全部 hook（补上 5 参数的 maxReportLatencyUs + handler 版本），
 *    现代 App 常用该重载，漏掉就等于没改。
 * 3. 同一 listener 注册多个步数 sensor 时复用同一个代理（v5 用 listener 单键覆盖，第二个 sensor 会顶掉第一个）。
 * 4. 步频/速率可配：quick_ramp=true 走“快速刷”（默认 3000 步/分，200ms 一次事件），
 *    quick_ramp=false 走真实步频（cadence_min~max 步/分，1 步一 tick），
 *    健康跑/乐跑这类会算步频的 App 必须用后者，否则步频 3000 会被判异常。
 * 5. 真实步数基准做回退保护；事件时间戳用 elapsedRealtimeNanos 单调递增；STEP_DETECTOR 同步注入。
 * 6. 达到目标后写盘停表；UI 改大目标或点重置可继续，不再“already done 永久卡死”。
 */
public class StepSimModule extends XposedModule {
    private static final String TAG = "StepSim";
    private static final String PREFS = "step_sim";
    private static final String STATE_NAME = "step_ramp.state";
    private static final String LOCK_NAME = "step_ramp.lock";
    /** v5 的旧状态目录（仅微信兼容迁移用） */
    private static final String LEGACY_DIR = "/data/data/com.tencent.mm/files";
    private static final int DEFAULT_RAMP_PER_MIN = 3000;
    private static final int QUICK_TICK_MS = 200;
    private static final int MIN_TICK_MS = 100;
    private static final int MAX_PROXIES = 24;
    private static volatile Constructor<SensorEvent> sEventCtor;

    private final Map<Object, StepProxy> proxies = new ConcurrentHashMap<>();
    private final List<StepProxy> all = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private volatile String pkg = "?";
    private volatile boolean enabled;
    private volatile boolean directMode;
    private volatile boolean quickRamp = true;
    private volatile int target;
    private volatile int rampPerMin = DEFAULT_RAMP_PER_MIN;
    private volatile int cadenceMin = 165;
    private volatile int cadenceMax = 180;
    private volatile int resetToken;
    private volatile int lastToken = -1;

    /** 已注入步数（今日），由 ramp holder 进程推进 */
    private volatile int injected;
    /**
     * 冻结的真实计步基准：输出 = baseReal + injected。
     * v1.12.32 之前用「实时真实值 + injected」，用户真走路时微信显示会超过目标（目标 20000 → 显示 23000）。
     * 冻结基准后微信显示 ≈ 目标值，不再过冲。
     */
    private volatile float baseReal;
    private volatile boolean hasBase;
    /** 校准偏移：目标注入量 = 设定步数 - offset，用来扣掉今天已经显示过/叠加过的步数 */
    private volatile int setSteps;
    private volatile int calibOffset;
    private volatile int calibDisplay;
    private volatile int calibToken;
    private volatile int lastCalibToken = -1;
    private volatile String day = "";
    private volatile boolean holder;
    private volatile boolean hooked;
    private volatile int loggedAt = -1;

    private RandomAccessFile lockRaf;
    private FileLock lock;

    // ------------------------------------------------------------------ 生命周期

    @Override
    public void onPackageLoaded(XposedModuleInterface.PackageLoadedParam param) {
        if (param == null) {
            return;
        }
        String name = param.getPackageName();
        if (name == null || "android".equals(name) || "com.laoba.multitool".equals(name)) {
            return;
        }
        pkg = name;

        loadConfig();
        readState();
        applyResetIfNeeded();
        applyCalibration();
        acquireLock();
        watchPrefs();
        installHooks();
        handler.removeCallbacks(poller);
        handler.postDelayed(poller, 1000);

        log(4, TAG, "loaded pkg=" + pkg
                + " enabled=" + enabled
                + " direct=" + directMode
                + " quick=" + quickRamp
                + " target=" + target
                + " injected=" + injected
                + " holder=" + holder
                + " state=" + stateFile().getAbsolutePath());
    }

    /**
     * 1 秒轮询 Provider：UI 改完配置（目标步数/步频/开关/重置）最多 1 秒生效，
     * 不需要重启微信；到目标停表后把目标改大也会自动续跑。
     */
    private final Runnable poller = new Runnable() {
        @Override
        public void run() {
            try {
                int prevTarget = target;
                boolean prevEnabled = enabled;
                loadConfig();
                applyResetIfNeeded();
                applyCalibration();
                if (!enabled) {
                    if (holder) {
                        stopRamp("disabled");
                    }
                } else if (!holder) {
                    if (injected < target || target != prevTarget) {
                        acquireLock();
                    }
                } else if (injected >= target) {
                    // 到目标后停表；若目标被改大，下一轮 acquireLock 会重启
                    stopRamp("done");
                }
                if (prevEnabled != enabled) {
                    log(4, TAG, "poll state change pkg=" + pkg + " enabled=" + enabled
                            + " target=" + target + " injected=" + injected + " holder=" + holder);
                }
            } catch (Throwable ignored) {
            }
            handler.postDelayed(this, 1000);
        }
    };

    private void watchPrefs() {
        try {
            getRemotePreferences(PREFS).registerOnSharedPreferenceChangeListener((sp, key) -> {
                loadConfig();
                readState();
                applyResetIfNeeded();
                applyCalibration();
                if (enabled && directMode) {
                    if (!holder) {
                        acquireLock();
                    } else {
                        restartTicker();
                    }
                } else {
                    stopRamp("disabled");
                }
                log(4, TAG, "config update pkg=" + pkg + " enabled=" + enabled
                        + " direct=" + directMode + " target=" + target
                        + " injected=" + injected + " holder=" + holder);
            });
        } catch (Throwable t) {
            log(6, TAG, "watch prefs failed", t);
        }
    }

    // ------------------------------------------------------------------ 配置

    private void loadConfig() {
        int cfgEnabled = 0, cfgDirect = 0, cfgSteps = 0, cfgMin = 0, cfgMax = 0;
        int cfgQuick = -1, cfgRamp = 0, cfgReset = 0;

        // 通道 1：LSPosed 远程配置
        try {
            SharedPreferences sp = getRemotePreferences(PREFS);
            if (sp != null) {
                cfgEnabled = sp.getBoolean("enabled", false) ? 1 : 0;
                cfgDirect = sp.getBoolean("direct_mode", false) ? 1 : 0;
                cfgSteps = sp.getInt("direct_steps", 0);
                cfgMin = sp.getInt("cadence_min", 0);
                cfgMax = sp.getInt("cadence_max", 0);
                cfgQuick = sp.getBoolean("quick_ramp", true) ? 1 : 0;
                cfgRamp = sp.getInt("ramp_per_min", 0);
            }
        } catch (Throwable ignored) {
        }

        // 通道 2：本机 Provider（UI 保存即生效，不依赖框架服务）
        Cursor c = null;
        try {
            Context ctx = appContext();
            if (ctx != null) {
                c = ctx.getContentResolver().query(
                        Uri.parse("content://com.laoba.multitool.stepconfig"),
                        null, null, null, null);
                if (c != null && c.moveToFirst() && c.getColumnCount() >= 5) {
                    cfgEnabled = c.getInt(0);
                    cfgDirect = c.getInt(1);
                    cfgSteps = c.getInt(2);
                    cfgMin = c.getInt(3);
                    cfgMax = c.getInt(4);
                    if (c.getColumnCount() >= 6) {
                        cfgQuick = c.getInt(5);
                    }
                    if (c.getColumnCount() >= 7) {
                        cfgRamp = c.getInt(6);
                    }
                    if (c.getColumnCount() >= 8) {
                        cfgReset = c.getInt(7);
                    }
                    if (c.getColumnCount() >= 10) {
                        calibDisplay = c.getInt(8);
                        calibToken = c.getInt(9);
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Throwable ignored) {
                }
            }
        }

        enabled = cfgEnabled == 1;
        // 只要模块启用就注入；direct_mode 只是历史开关，忽略它的 false，避免误关后整模块静默不涨
        directMode = true;
        quickRamp = cfgQuick != 0; // -1（未配置）与 1 都走快速模式
        resetToken = cfgReset;
        setSteps = clamp(cfgSteps, 0, 200000);
        target = clamp(setSteps - calibOffset, 0, 200000);
        cadenceMin = clamp(cfgMin <= 0 ? 165 : cfgMin, 30, 6000);
        cadenceMax = clamp(cfgMax <= cadenceMin ? cadenceMin + 15 : cfgMax, cadenceMin + 1, 6000);
        rampPerMin = clamp(cfgRamp <= 0 ? DEFAULT_RAMP_PER_MIN : cfgRamp, 60, 6000);
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // ------------------------------------------------------------------ 状态落盘

    private File filesDir() {
        try {
            Context ctx = appContext();
            if (ctx != null) {
                File f = ctx.getFilesDir();
                if (f != null) {
                    return f;
                }
            }
        } catch (Throwable ignored) {
        }
        return new File("/data/data/" + pkg + "/files");
    }

    private File stateFile() {
        return new File(filesDir(), STATE_NAME);
    }

    private File lockFile() {
        return new File(filesDir(), LOCK_NAME);
    }

    private String today() {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
    }

    private void readState() {
        String date = today();
        int off = 0;
        int fileTarget = 0;
        File f = stateFile();
        if (!f.exists() && "com.tencent.mm".equals(pkg)) {
            File legacy = new File(LEGACY_DIR, STATE_NAME);
            if (legacy.exists()) {
                f = legacy;
            }
        }
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) Math.min(Math.max(f.length(), 1), 256)];
            int n = in.read(buf);
            String s = new String(buf, 0, Math.max(0, n), "UTF-8").trim();
            String[] parts = s.split("\\|");
            if (parts.length >= 3) {
                if (date.equals(parts[0])) {
                    off = parseInt(parts[1], 0);
                }
                fileTarget = parseInt(parts[2], 0);
                if (parts.length >= 4) {
                    try {
                        baseReal = Float.parseFloat(parts[3]);
                        hasBase = baseReal > 0f;
                    } catch (Throwable ignored) {
                    }
                }
                if (parts.length >= 5) {
                    calibOffset = parseInt(parts[4], 0);
                }
            }
        } catch (Throwable ignored) {
        }
        if (target <= 0 && fileTarget > 0) {
            target = fileTarget;
        }
        if (!day.isEmpty() && !date.equals(day)) {
            off = 0;
            calibOffset = 0;
            // 跨天重新冻结真实基准：新的一天从当天第一次读到的计步值起算，
            // 微信的今日基准同时归零，输出 baseReal + injected 就等于今天的步数
            hasBase = false;
            baseReal = 0f;
        }
        day = date;
        injected = Math.max(0, Math.min(off, 200000));
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    private void writeState() {
        File f = stateFile();
        String payload = day + "|" + injected + "|" + target + "|" + baseReal + "|" + calibOffset;
        try {
            File dir = f.getParentFile();
            if (dir != null && !dir.exists()) {
                dir.mkdirs();
            }
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(payload.getBytes("UTF-8"));
            }
        } catch (Throwable t) {
            log(6, TAG, "write state failed: " + f, t);
        }
        // 进度回传：只有真正涨步的 holder 才回传，避免 webview 等旁进程用 0 覆盖真实进度
        if (!holder) {
            return;
        }
        try {
            Context ctx = appContext();
            if (ctx != null) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put("pkg", pkg);
                cv.put("day", day);
                cv.put("injected", injected);
                cv.put("target", target);
                ctx.getContentResolver().insert(
                        Uri.parse("content://com.laoba.multitool.stepconfig/progress"), cv);
            }
        } catch (Throwable t) {
            log(6, TAG, "progress insert failed in " + pkg, t);
        }
    }

    /** UI 的「重置今日进度」用 reset_token 递增通知，不依赖 root / 目标 App 私有目录权限 */
    private void applyResetIfNeeded() {
        if (resetToken == lastToken) {
            return;
        }
        boolean first = lastToken == -1;
        lastToken = resetToken;
        if (first) {
            return;
        }
        log(4, TAG, "reset token " + resetToken + " in " + pkg + ", injected " + injected + " -> 0");
        injected = 0;
        day = today();
        writeState();
        if (holder && enabled && directMode) {
            restartTicker();
        }
    }

    /**
     * 校准：UI 里填「微信现在显示的步数」，模块把注入目标扣掉「显示值 - 已注入」，
     * 使最终显示落在设定值上（微信步数只增不减，所以今天已经超出的部分撤不回，只能止血）。
     * offset 存在 state 第 5 段，跨天自动清零。
     */
    private void applyCalibration() {
        if (calibToken == lastCalibToken) {
            return;
        }
        boolean first = lastCalibToken == -1;
        lastCalibToken = calibToken;
        if (first) {
            return;
        }
        calibOffset = Math.max(0, calibDisplay - injected);
        target = clamp(Math.max(0, setSteps - calibOffset), 0, 200000);
        log(4, TAG, "calibrated display=" + calibDisplay + " injected=" + injected
                + " offset=" + calibOffset + " target=" + target + " in " + pkg);
        if (holder) {
            writeState();
            if (injected >= target) {
                stopRamp("calibrated");
            }
        }
    }

    // ------------------------------------------------------------------ 单 holder

    private void acquireLock() {
        if (!enabled || !directMode) {
            return;
        }
        if (holder) {
            return;
        }
        if (target <= 0) {
            log(4, TAG, "no target set, stay idle in " + pkg);
            return;
        }
        try {
            File lf = lockFile();
            File dir = lf.getParentFile();
            if (dir != null && !dir.exists()) {
                dir.mkdirs();
            }
            lockRaf = new RandomAccessFile(lf, "rw");
            FileLock got = lockRaf.getChannel().tryLock();
            if (got == null) {
                try {
                    lockRaf.close();
                } catch (Throwable ignored) {
                }
                lockRaf = null;
                return; // 其他进程正在涨步
            }
            lock = got;
            holder = true;
            readState();
            if (injected >= target) {
                stopRamp("already done");
                return;
            }
            log(4, TAG, "ramp holder in " + pkg + " " + injected + "/" + target
                    + (quickRamp ? " quick" : " cadence"));
            restartTicker();
        } catch (Throwable t) {
            holder = false;
            log(6, TAG, "acquire lock failed in " + pkg + " (" + lockFile() + ")", t);
        }
    }

    private void stopRamp(String why) {
        handler.removeCallbacks(ticker);
        if (holder) {
            writeState();
        }
        if (lock != null) {
            try {
                lock.release();
            } catch (Throwable ignored) {
            }
            lock = null;
        }
        if (lockRaf != null) {
            try {
                lockRaf.close();
            } catch (Throwable ignored) {
            }
            lockRaf = null;
        }
        if (holder) {
            log(4, TAG, "ramp stopped (" + why + ") at " + injected + "/" + target + " in " + pkg);
        }
        holder = false;
    }

    private void restartTicker() {
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 200);
    }

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            try {
                if (!enabled || !directMode || !holder) {
                    return;
                }
                if (target <= 0 || injected >= target) {
                    stopRamp("done");
                    return;
                }
                int delta = nextDelta();
                if (delta <= 0) {
                    delta = 1;
                }
                if (injected + delta > target) {
                    delta = target - injected;
                }
                injected += delta;
                if (injected >= target || injected - loggedAt >= 200) {
                    loggedAt = injected;
                    writeState();
                    log(4, TAG, "ramp " + injected + "/" + target + " in " + pkg
                            + " listeners=" + all.size());
                }
                emitAll(delta);
                handler.postDelayed(this, tickIntervalMs());
            } catch (Throwable t) {
                log(6, TAG, "ticker error in " + pkg, t);
                handler.postDelayed(this, 1000);
            }
        }
    };

    private int tickIntervalMs() {
        if (quickRamp) {
            return QUICK_TICK_MS;
        }
        int lo = cadenceMin;
        int hi = Math.max(cadenceMax, lo + 1);
        int cadence = lo + random.nextInt(hi - lo + 1);
        return Math.max(MIN_TICK_MS, 60000 / Math.max(cadence, 1));
    }

    private int nextDelta() {
        if (quickRamp) {
            double perTick = rampPerMin * (QUICK_TICK_MS / 60000.0);
            return Math.max(1, (int) Math.round(perTick));
        }
        return 1;
    }

    private void emitAll(int delta) {
        long now = SystemClock.elapsedRealtimeNanos();
        for (StepProxy p : new ArrayList<>(all)) {
            p.emit(now, delta);
        }
    }

    /**
     * 微信 8.0.79 会不断 new 新的监听器注册且不注销，代理会无限增长；
     * 超过上限时丢弃最早创建的那批（它们仍转发真实事件，只是不再主动注入）。
     */
    private void trimProxies() {
        if (all.size() < MAX_PROXIES) {
            return;
        }
        int drop = Math.max(1, all.size() - MAX_PROXIES + 1);
        for (int i = 0; i < drop && !all.isEmpty(); i++) {
            StepProxy old = all.remove(0);
            old.registered = false;
            for (Map.Entry<Object, StepProxy> e : proxies.entrySet()) {
                if (e.getValue() == old) {
                    proxies.remove(e.getKey());
                    break;
                }
            }
        }
        log(4, TAG, "trim proxies in " + pkg + " now=" + all.size());
    }

    // ------------------------------------------------------------------ Hook

    private void installHooks() {
        if (hooked) {
            return;
        }
        int ok = 0;
        ok += hookRegister(SensorEventListener.class, Sensor.class, int.class);
        ok += hookRegister(SensorEventListener.class, Sensor.class, int.class, Handler.class);
        ok += hookRegister(SensorEventListener.class, Sensor.class, int.class, int.class);
        ok += hookRegister(SensorEventListener.class, Sensor.class, int.class, int.class, Handler.class);
        ok += hookUnregister(SensorEventListener.class);
        ok += hookUnregister(SensorEventListener.class, Sensor.class);
        hooked = ok > 0;
        log(4, TAG, "hooks installed in " + pkg + " methods=" + ok);
    }

    private int hookRegister(Class<?>... parameterTypes) {
        try {
            final Method method = SensorManager.class.getDeclaredMethod("registerListener", parameterTypes);
            hook(method).intercept(chain -> {
                try {
                    Object[] args = chain.getArgs().toArray();
                    Sensor sensor = findArg(args, Sensor.class);
                    SensorEventListener listener = findArg(args, SensorEventListener.class);
                    if (listener instanceof StepProxy) {
                        // SDK/框架内部把已替换的代理再次注册，直接透传避免重复注入
                        return chain.proceed();
                    }
                    if (sensor != null && listener != null && isStepSensor(sensor.getType())) {
                        StepProxy proxy = proxies.get(listener);
                        if (proxy == null) {
                            proxy = new StepProxy(listener);
                            proxies.put(listener, proxy);
                            trimProxies();
                            all.add(proxy);
                        }
                        proxy.addSensor(sensor);
                        if (proxy.registered) {
                            return null;
                        }
                        Object result = chain.proceed(replaceArg(args, listener, proxy));
                        proxy.registered = true;
                        if (all.size() <= 3) {
                            log(4, TAG, "hooked "
                                    + (sensor.getType() == Sensor.TYPE_STEP_COUNTER ? "STEP_COUNTER" : "STEP_DETECTOR")
                                    + " in " + pkg + " listener=" + listener.getClass().getName()
                                    + " proxies=" + all.size());
                        }
                        return result;
                    }
                } catch (Throwable t) {
                    log(6, TAG, "register intercept failed in " + pkg, t);
                }
                return chain.proceed();
            });
            return 1;
        } catch (NoSuchMethodException e) {
            return 0;
        } catch (Throwable t) {
            log(6, TAG, "hook register failed", t);
            return 0;
        }
    }

    private int hookUnregister(Class<?>... parameterTypes) {
        try {
            final Method method = SensorManager.class.getDeclaredMethod("unregisterListener", parameterTypes);
            final boolean withSensor = parameterTypes.length > 1;
            hook(method).intercept(chain -> {
                try {
                    Object[] args = chain.getArgs().toArray();
                    SensorEventListener listener = findArg(args, SensorEventListener.class);
                    if (listener != null) {
                        StepProxy proxy = proxies.get(listener);
                        if (proxy != null) {
                            if (withSensor) {
                                Sensor sensor = findArg(args, Sensor.class);
                                if (sensor != null) {
                                    proxy.removeSensor(sensor.getType());
                                }
                            } else {
                                proxy.registered = false;
                                proxies.remove(listener);
                                all.remove(proxy);
                            }
                            return chain.proceed(replaceArg(args, listener, proxy));
                        }
                    }
                } catch (Throwable t) {
                    log(6, TAG, "unregister intercept failed in " + pkg, t);
                }
                return chain.proceed();
            });
            return 1;
        } catch (NoSuchMethodException e) {
            return 0;
        } catch (Throwable t) {
            log(6, TAG, "hook unregister failed", t);
            return 0;
        }
    }

    private static boolean isStepSensor(int type) {
        return type == Sensor.TYPE_STEP_COUNTER || type == Sensor.TYPE_STEP_DETECTOR;
    }

    private static <T> T findArg(Object[] args, Class<T> type) {
        if (args != null) {
            for (Object arg : args) {
                if (type.isInstance(arg)) {
                    return type.cast(arg);
                }
            }
        }
        return null;
    }

    private static Object[] replaceArg(Object[] args, Object from, Object to) {
        Object[] out = args.clone();
        for (int i = 0; i < out.length; i++) {
            if (out[i] == from) {
                out[i] = to;
            }
        }
        return out;
    }

    private Context appContext() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            Object app = at.getMethod("getApplication").invoke(thread);
            if (app instanceof Context) {
                return (Context) app;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    // ------------------------------------------------------------------ 代理

    private final class StepProxy implements SensorEventListener {
        private final SensorEventListener target;
        private final Map<Integer, Sensor> sensors = new HashMap<>();
        private volatile boolean registered;
        private volatile float lastEmitted;
        private volatile long lastTs;

        StepProxy(SensorEventListener target) {
            this.target = target;
        }

        synchronized void addSensor(Sensor sensor) {
            sensors.put(sensor.getType(), sensor);
        }

        synchronized void removeSensor(int type) {
            sensors.remove(type);
        }

        void emit(long now, int delta) {
            if (!registered || !enabled || !directMode) {
                return;
            }
            try {
                if (sensors.containsKey(Sensor.TYPE_STEP_COUNTER)) {
                    Sensor sensor = sensors.get(Sensor.TYPE_STEP_COUNTER);
                    SensorEvent event = createEvent(1, sensor);
                    float base = hasBase ? baseReal : 0f;
                    float out = base + injected;
                    if (out < lastEmitted) {
                        out = lastEmitted;
                    }
                    lastEmitted = out;
                    event.values[0] = out;
                    event.timestamp = stamp(now);
                    target.onSensorChanged(event);
                }
                if (sensors.containsKey(Sensor.TYPE_STEP_DETECTOR)) {
                    Sensor sensor = sensors.get(Sensor.TYPE_STEP_DETECTOR);
                    int n = Math.max(1, Math.min(delta, 4));
                    for (int i = 0; i < n; i++) {
                        SensorEvent event = createEvent(1, sensor);
                        event.values[0] = 1f;
                        event.timestamp = stamp(now);
                        target.onSensorChanged(event);
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        private synchronized long stamp(long now) {
            long ts = now > lastTs ? now : lastTs + 1;
            lastTs = ts;
            return ts;
        }

        private SensorEvent createEvent(int size, Sensor sensor) throws Exception {
            Constructor<SensorEvent> ctor = sEventCtor;
            if (ctor == null) {
                ctor = SensorEvent.class.getDeclaredConstructor(int.class);
                ctor.setAccessible(true);
                sEventCtor = ctor;
            }
            SensorEvent event = ctor.newInstance(size);
            event.sensor = sensor;
            event.accuracy = 3;
            return event;
        }

        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event == null || event.sensor == null) {
                target.onSensorChanged(event);
                return;
            }
            int type = event.sensor.getType();
            if (type == Sensor.TYPE_STEP_COUNTER) {
                float real = event.values[0];
                // 只冻结一次基准：真实走动不再叠加到显示值上，避免超过目标；
                // 设备重启/传感器复位（回落 >500）时重新冻结。
                if (!hasBase || real < baseReal - 500f) {
                    baseReal = real;
                    hasBase = true;
                    if (enabled) {
                        writeState();
                    }
                }
                if (!enabled || !directMode) {
                    target.onSensorChanged(event);
                    return;
                }
                float out = baseReal + injected;
                if (out < lastEmitted) {
                    out = lastEmitted;
                }
                lastEmitted = out;
                event.values[0] = out;
                target.onSensorChanged(event);
                return;
            }
            if (type == Sensor.TYPE_STEP_DETECTOR) {
                if (!enabled || !directMode) {
                    target.onSensorChanged(event);
                }
                // 注入模式下丢弃真实步进事件，避免与注入的步数重复计数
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
