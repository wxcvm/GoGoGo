package com.laoba.multitool.service;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationManager;
import android.location.provider.ProviderProperties;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Process;
import android.os.SystemClock;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.preference.PreferenceManager;

import com.elvishew.xlog.XLog;
import com.laoba.multitool.MainActivity;
import com.laoba.multitool.R;
import com.laoba.multitool.joystick.JoyStick;

import java.util.List;
import java.util.Random;

public class ServiceGo extends Service {
    public static final double DEFAULT_LAT = 36.667662;
    public static final double DEFAULT_LNG = 117.027707;
    public static final double DEFAULT_ALT = 55.0D;
    public static final float DEFAULT_BEA = 0.0F;

    private volatile double mCurLat = DEFAULT_LAT;
    private volatile double mCurLng = DEFAULT_LNG;
    private volatile double mCurAlt = DEFAULT_ALT;
    private volatile float mCurBea = DEFAULT_BEA;
    private double mSpeed = 1.2;

    private static final int HANDLER_MSG_ID = 0;
    private static final String SERVICE_GO_HANDLER_NAME = "ServiceGoLocation";

    // 通知相关常量
    private static final int SERVICE_GO_NOTE_ID = 1;
    private static final String SERVICE_GO_NOTE_CHANNEL_ID = "SERVICE_GO_NOTE";
    private static final String SERVICE_GO_NOTE_CHANNEL_NAME = "SERVICE_GO_NOTE";
    // 停止服务的 Action
    private static final String SERVICE_GO_NOTE_ACTION_STOP_ROUTE = "StopRoute";

    private LocationManager mLocManager;
    private HandlerThread mLocHandlerThread;
    private Handler mLocHandler;
    private boolean isStop = false;

    // 位置状态：没有设置过模拟位置前不注入，避免默认坐标（济南）导致"定位跑到别的省"
    private SharedPreferences mPrefs;
    private volatile boolean mHasPosition = false;
    private volatile boolean mInjectionEnabled = false; // 未开始模拟/传送前不注入，避免后台一直挂在模拟定位状态
    private volatile String mLastProviderError = null;
    private boolean mProviderErrorReported = false;
    private boolean mSuppressErrorReport = false;
    private boolean mFusedProviderReady = false;
    private int mLoopCounter = 0;
    private boolean mProvidersEnsured = false;
    private boolean mNotificationStarted = false;
    private boolean mGpsProviderReady = false;
    private boolean mNetworkProviderReady = false;
    private long mLastProviderRetryMs = 0;

    private static final String PROVIDER_FUSED = "fused";
    private static final String PREF_LAT = "last_mock_lat";
    private static final String PREF_LNG = "last_mock_lng";
    private static final String PREF_ALT = "last_mock_alt";
    private static final String PREF_NAME = "last_mock_name";

    // 摇杆对象（已禁用，但保留变量以防报错）
    private JoyStick mJoyStick;

    // === 模拟与循环相关变量 ===
    private volatile boolean isRouteSimulating = false;
    private volatile List<double[]> mRoutePoints;
    private int mCurrentRouteIndex = 0;
    private float mDistanceTraveledInSegment = 0;
    private int mTargetLoopCount = 1;
    private int mCurrentLoopCount = 0;

    // === 速度浮动相关 ===
    private boolean isSpeedFloat = false;
    private Random mRandom = new Random();

    // === 步频/步幅（按步控制运动）===
    private double mCadence = 0;          // 步/分钟；大于 0 时按步频模式运动
    private double mStrideLength = 0;     // 步幅（米/步）
    private double mStepAccumulator = 0;  // 不足一步的累计
    private long mLastTickNanos = 0;      // 上一次 tick 的时间戳
    private long mTotalSteps = 0;         // 本次模拟累计步数

    // === 回调接口 ===
    public interface OnLocationUpdateListener {
        void onLocationUpdate(double lng, double lat, float bearing);
    }
    private OnLocationUpdateListener mLocationUpdateListener;

    private final ServiceGoBinder mBinder = new ServiceGoBinder();

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mLocManager = (LocationManager) this.getSystemService(Context.LOCATION_SERVICE);
        mPrefs = PreferenceManager.getDefaultSharedPreferences(this);
        loadLastPositionIntoState();
        initGoLocation();
        initJoyStick();
        // 注意：这里不要初始化 TestProvider / 前台通知。
        // 启动 App 只是 bindService 拿 Binder，若此时创建 provider，未授权模拟定位就会
        // 弹“模拟定位未生效”，且白白挂一条通知。改为真正开始注入时再初始化。
    }

    /** 真正开始注入前才初始化 TestProvider 和前台通知 */
    private void ensureInjectionReady() {
        if (!mProvidersEnsured) {
            mProvidersEnsured = true;
            ensureTestProviders();
        }
        if (!mNotificationStarted) {
            mNotificationStarted = true;
            try {
                initNotification();
            } catch (Exception e) {
                XLog.e("ServiceGo: initNotification failed: " + e);
            }
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // === 核心逻辑：拦截停止指令 ===
        if (intent != null && SERVICE_GO_NOTE_ACTION_STOP_ROUTE.equals(intent.getAction())) {
            XLog.i("ServiceGo: Received Stop Command from Notification.");
            stopSelf(); // 直接终止服务，会触发 onDestroy
            return START_NOT_STICKY;
        }

        // 只有显式携带坐标时才覆盖位置；裸 startService（如路线页）不再重置成默认坐标
        if (intent != null && intent.hasExtra(MainActivity.LAT_MSG_ID)) {
            mCurLng = intent.getDoubleExtra(MainActivity.LNG_MSG_ID, mCurLng);
            mCurLat = intent.getDoubleExtra(MainActivity.LAT_MSG_ID, mCurLat);
            mCurAlt = intent.getDoubleExtra(MainActivity.ALT_MSG_ID, mCurAlt);
            mHasPosition = true;
            mInjectionEnabled = true;
            ensureInjectionReady();
            saveLastPosition();
        }
        if (mJoyStick != null) {
            mJoyStick.setCurrentPosition(mCurLng, mCurLat, mCurAlt);
        }
        return super.onStartCommand(intent, flags, startId);
    }
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        XLog.i("ServiceGo: 监测到后台任务被清理，即将停止模拟服务");

        // 停止模拟状态
        isRouteSimulating = false;

        // 移除前台通知（参数 true 表示同时移除状态栏通知）
        stopForeground(true);

        // 停止服务，这将触发 onDestroy() 进行彻底的资源释放（如移除模拟定位提供者）
        stopSelf();
    }
    @Override
    public void onDestroy() {
        isStop = true;
        mProvidersEnsured = false;
        mNotificationStarted = false;
        mGpsProviderReady = false;
        mNetworkProviderReady = false;
        saveLastPosition();

        // 停止并移除位置更新线程
        if (mLocHandler != null) {
            mLocHandler.removeMessages(HANDLER_MSG_ID);
        }
        if (mLocHandlerThread != null) {
            mLocHandlerThread.quit();
        }

        // 销毁摇杆
        if (mJoyStick != null) {
            mJoyStick.destroy();
        }

        // 移除模拟定位提供者
        removeTestProvider(LocationManager.NETWORK_PROVIDER);
        removeTestProvider(LocationManager.GPS_PROVIDER);
        removeTestProvider(PROVIDER_FUSED);

        // 移除前台通知
        stopForeground(STOP_FOREGROUND_REMOVE);

        XLog.i("ServiceGo: Service Destroyed fully.");
        super.onDestroy();
    }

    private void initNotification() {
        NotificationChannel mChannel = new NotificationChannel(SERVICE_GO_NOTE_CHANNEL_ID, SERVICE_GO_NOTE_CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT);
        NotificationManager notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.createNotificationChannel(mChannel);
        }

        // 点击通知主体跳转回 MainActivity
        Intent clickIntent = new Intent(this, MainActivity.class);
        PendingIntent clickPI = PendingIntent.getActivity(this, 1, clickIntent, PendingIntent.FLAG_IMMUTABLE);

        // === 关键修改：创建直接发送给 Service 的 Intent ===
        Intent stopIntent = new Intent(this, ServiceGo.class);
        stopIntent.setAction(SERVICE_GO_NOTE_ACTION_STOP_ROUTE);
        // 使用 getService 而不是 getBroadcast
        PendingIntent stopPendingPI = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(this, SERVICE_GO_NOTE_CHANNEL_ID)
                .setChannelId(SERVICE_GO_NOTE_CHANNEL_ID)
                .setContentTitle(getResources().getString(R.string.app_name))
                .setContentText(getResources().getString(R.string.app_service_tips))
                .setContentIntent(clickPI)
                .addAction(new NotificationCompat.Action(null, "停止模拟", stopPendingPI)) // 按钮点击后触发 onStartCommand
                .setSmallIcon(R.mipmap.ic_launcher)
                .build();

        startForeground(SERVICE_GO_NOTE_ID, notification);
    }

    private void initJoyStick() {
        // 禁用摇杆，保持为空
        XLog.i("ServiceGo: JoyStick disabled by user request.");
    }

    private void initGoLocation() {
        mLocHandlerThread = new HandlerThread(SERVICE_GO_HANDLER_NAME, Process.THREAD_PRIORITY_FOREGROUND);
        mLocHandlerThread.start();
        mLocHandler = new Handler(mLocHandlerThread.getLooper()) {
            @Override
            public void handleMessage(@NonNull Message msg) {
                try {
                    Thread.sleep(100);
                    if (!isStop) {
                        if (isRouteSimulating && mRoutePoints != null && mRoutePoints.size() > 1) {
                            processRouteStep();
                        }
                        mLoopCounter++;
                        if (mHasPosition && mInjectionEnabled) {
                            if (mLoopCounter % 50 == 1) {
                                // 每 5 秒兜底检查一次 Provider，防止被系统/其他应用重置
                                ensureTestProviders();
                            }
                            setLocationNetwork();
                            setLocationGPS();
                            setLocationFused();
                        }
                        if (mLocationUpdateListener != null) {
                            mLocationUpdateListener.onLocationUpdate(mCurLng, mCurLat, mCurBea);
                        }
                        sendEmptyMessage(HANDLER_MSG_ID);
                    }
                } catch (InterruptedException e) {
                    XLog.e("SERVICEGO: ERROR - handleMessage");
                    Thread.currentThread().interrupt();
                }
            }
        };
        mLocHandler.sendEmptyMessage(HANDLER_MSG_ID);
    }

    private void processRouteStep() {
        if (mRoutePoints == null || mRoutePoints.size() < 2) return;

        // 用真实经过时间计算位移，避免 sleep/调度抖动导致速度失真
        long now = System.nanoTime();
        double elapsedSec = (mLastTickNanos == 0) ? 0.1 : (now - mLastTickNanos) / 1_000_000_000.0;
        mLastTickNanos = now;
        if (elapsedSec <= 0) return;
        // 后台/息屏时 Handler 可能被系统节流，若把 elapsedSec 截断成 1 秒，
        // 模拟速度就会比设定值慢好几倍（配速变慢）。这里按真实经过时间补进度。
        if (elapsedSec > 120.0) elapsedSec = 120.0; // 极端休眠兜底，避免一次跳太远

        double stepDistance;
        if (mCadence > 0 && mStrideLength > 0) {
            // 步频模式：每 60/cadence 秒走一步，每步 stride 米；不足一步时等待
            mStepAccumulator += elapsedSec * (mCadence / 60.0);
            long steps = (long) Math.floor(mStepAccumulator);
            if (steps <= 0) return;
            mStepAccumulator -= steps;
            mTotalSteps += steps;
            stepDistance = steps * mStrideLength;
        } else {
            // 速度模式：按 m/s 连续前进
            double currentStepSpeed = mSpeed;
            if (isSpeedFloat) {
                double factor = 0.9 + (mRandom.nextDouble() * 0.2); // 0.9 ~ 1.1
                currentStepSpeed = mSpeed * factor;
            }
            stepDistance = currentStepSpeed * elapsedSec;
        }
        if (stepDistance <= 0) return;

        // 沿折线前进 stepDistance，可能跨过多段
        double remaining = stepDistance;
        int guard = 0;
        while (remaining > 1e-6 && isRouteSimulating && guard++ < 10000) {
            if (mCurrentRouteIndex >= mRoutePoints.size() - 1) {
                mCurrentLoopCount++;
                if (mCurrentLoopCount < mTargetLoopCount) {
                    // 循环模式：回到起点
                    mCurrentRouteIndex = 0;
                    mDistanceTraveledInSegment = 0;
                    double[] first = mRoutePoints.get(0);
                    mCurLng = first[0];
                    mCurLat = first[1];
                    continue;
                } else {
                    // 结束模拟（位置留在终点）
                    isRouteSimulating = false;
                    return;
                }
            }
            double[] startPoint = mRoutePoints.get(mCurrentRouteIndex);
            double[] endPoint = mRoutePoints.get(mCurrentRouteIndex + 1);
            float[] results = new float[2];
            Location.distanceBetween(startPoint[1], startPoint[0], endPoint[1], endPoint[0], results);
            float totalSegmentDistance = results[0];
            float bearing = results[1];
            mCurBea = bearing;
            if (totalSegmentDistance <= 0.01f) {
                // 重合点，直接跳过
                mCurrentRouteIndex++;
                mDistanceTraveledInSegment = 0;
                continue;
            }
            double need = totalSegmentDistance - mDistanceTraveledInSegment;
            if (remaining >= need) {
                remaining -= need;
                mDistanceTraveledInSegment = 0;
                mCurrentRouteIndex++;
                mCurLng = endPoint[0];
                mCurLat = endPoint[1];
            } else {
                mDistanceTraveledInSegment += (float) remaining;
                double ratio = mDistanceTraveledInSegment / totalSegmentDistance;
                mCurLat = startPoint[1] + (endPoint[1] - startPoint[1]) * ratio;
                mCurLng = startPoint[0] + (endPoint[0] - startPoint[0]) * ratio;
                remaining = 0;
            }
        }

        if (mJoyStick != null) mJoyStick.setCurrentPosition(mCurLng, mCurLat, mCurAlt);
    }

    // === Mock Location Providers ===
    private void removeTestProvider(String provider) {
        if (LocationManager.GPS_PROVIDER.equals(provider)) {
            mGpsProviderReady = false;
        } else if (LocationManager.NETWORK_PROVIDER.equals(provider)) {
            mNetworkProviderReady = false;
        } else if (PROVIDER_FUSED.equals(provider)) {
            mFusedProviderReady = false;
        }
        try {
            mLocManager.setTestProviderEnabled(provider, false);
        } catch (Exception ignored) {
        }
        try {
            mLocManager.removeTestProvider(provider);
        } catch (Exception ignored) {
        }
    }

    @SuppressLint("wrongconstant")
    private boolean addTestProvider(String provider, boolean coarse) {
        removeTestProvider(provider);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (coarse) {
                    mLocManager.addTestProvider(provider, true, false, true, true, true, true, true,
                            ProviderProperties.POWER_USAGE_LOW, ProviderProperties.ACCURACY_COARSE);
                } else {
                    mLocManager.addTestProvider(provider, false, true, false, false, true, true, true,
                            ProviderProperties.POWER_USAGE_HIGH, ProviderProperties.ACCURACY_FINE);
                }
            } else {
                if (coarse) {
                    mLocManager.addTestProvider(provider, true, false, true, true, true, true, true,
                            Criteria.POWER_LOW, Criteria.ACCURACY_COARSE);
                } else {
                    mLocManager.addTestProvider(provider, false, true, false, false, true, true, true,
                            Criteria.POWER_HIGH, Criteria.ACCURACY_FINE);
                }
            }
            try {
                mLocManager.setTestProviderEnabled(provider, true);
            } catch (Exception ignored) {
            }
            return true;
        } catch (Exception e) {
            reportProviderError("addTestProvider(" + provider + "): " + e.getMessage());
            return false;
        }
    }

    /** 注入失败时最多每 2 秒重试一次，避免每 100ms 反复 addTestProvider */
    private void retryProvidersIfDue() {
        if (android.os.SystemClock.elapsedRealtime() - mLastProviderRetryMs > 2000) {
            ensureTestProviders();
        }
    }

    private boolean isProviderOn(String provider) {
        try {
            return mLocManager.isProviderEnabled(provider);
        } catch (Exception e) {
            return false;
        }
    }

    private void addTestProviderFused() {
        // fused provider 在部分 ROM 上不可添加，失败属于正常情况，不弹错误提示
        mSuppressErrorReport = true;
        try {
            mFusedProviderReady = addTestProvider(PROVIDER_FUSED, false);
        } catch (Exception e) {
            mFusedProviderReady = false;
        } finally {
            mSuppressErrorReport = false;
        }
    }

    private void ensureTestProviders() {
        mLastProviderRetryMs = android.os.SystemClock.elapsedRealtime();
        // 重新初始化成功后清空上次的错误，避免状态里一直显示旧失败
        mLastProviderError = null;
        try {
            // 注意：不能用 isProviderEnabled 判断！真实 gps/network provider 本来就是启用的，
            // 之前因此跳过了 addTestProvider，随后 setTestProviderLocation 就报
            // “gps provider is not a test provider”。这里用“我们自己是否添加成功”来跟踪。
            if (!mGpsProviderReady) {
                mGpsProviderReady = addTestProvider(LocationManager.GPS_PROVIDER, false);
            }
            if (!mNetworkProviderReady) {
                mNetworkProviderReady = addTestProvider(LocationManager.NETWORK_PROVIDER, true);
            }
            if (!mFusedProviderReady) {
                addTestProviderFused();
            }
        } catch (Exception e) {
            reportProviderError("初始化模拟定位 Provider: " + e.getMessage());
        }
    }

    private Location buildMockLocation(String provider, boolean coarse) {
        Location loc = new Location(provider);
        loc.setAccuracy(coarse ? Criteria.ACCURACY_COARSE : Criteria.ACCURACY_FINE);
        loc.setAltitude(mCurAlt);
        loc.setBearing(mCurBea);
        loc.setLatitude(mCurLat);
        loc.setLongitude(mCurLng);
        loc.setTime(System.currentTimeMillis());
        loc.setSpeed((float) mSpeed);
        loc.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
        if (!coarse) {
            Bundle bundle = new Bundle();
            bundle.putInt("satellites", 7);
            loc.setExtras(bundle);
        }
        return loc;
    }

    private void setLocationGPS() {
        try {
            mLocManager.setTestProviderLocation(LocationManager.GPS_PROVIDER,
                    buildMockLocation(LocationManager.GPS_PROVIDER, false));
        } catch (Exception e) {
            mGpsProviderReady = false;
            retryProvidersIfDue();
            reportProviderError("GPS 模拟位置注入: " + e.getMessage());
        }
    }

    private void setLocationNetwork() {
        try {
            mLocManager.setTestProviderLocation(LocationManager.NETWORK_PROVIDER,
                    buildMockLocation(LocationManager.NETWORK_PROVIDER, true));
        } catch (Exception e) {
            mNetworkProviderReady = false;
            retryProvidersIfDue();
            reportProviderError("Network 模拟位置注入: " + e.getMessage());
        }
    }

    private void setLocationFused() {
        if (!mFusedProviderReady) {
            return;
        }
        try {
            mLocManager.setTestProviderLocation(PROVIDER_FUSED,
                    buildMockLocation(PROVIDER_FUSED, false));
        } catch (Exception e) {
            mFusedProviderReady = false;
        }
    }

    private void reportProviderError(String what) {
        // fused provider 在部分 ROM 上本来就加不上，属于可忽略错误：
        // 不能把它的失败记录成“定位注入失败”，否则会误报
        if (mSuppressErrorReport) {
            return;
        }
        mLastProviderError = what;
        if (mProviderErrorReported || !mInjectionEnabled) {
            return;
        }
        mProviderErrorReported = true;
        XLog.e("ServiceGo: " + what + " 失败，模拟定位可能不生效");
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(getApplicationContext(),
                "模拟定位未生效（" + what + "）。请到开发者选项把本应用设为“模拟位置信息应用”，并确认已授权定位权限",
                Toast.LENGTH_LONG).show());
    }

    private void saveLastPosition() {
        if (mPrefs == null || !mHasPosition) {
            return;
        }
        mPrefs.edit()
                .putString(PREF_LAT, Double.toString(mCurLat))
                .putString(PREF_LNG, Double.toString(mCurLng))
                .putString(PREF_ALT, Double.toString(mCurAlt))
                .apply();
    }

    private void loadLastPositionIntoState() {
        try {
            if (mPrefs == null) {
                return;
            }
            String lat = mPrefs.getString(PREF_LAT, null);
            String lng = mPrefs.getString(PREF_LNG, null);
            if (lat == null || lng == null) {
                return;
            }
            mCurLat = Double.parseDouble(lat);
            mCurLng = Double.parseDouble(lng);
            mCurAlt = Double.parseDouble(mPrefs.getString(PREF_ALT, Double.toString(DEFAULT_ALT)));
            mHasPosition = true;
            XLog.i("ServiceGo: 恢复上次模拟位置 " + mCurLat + "," + mCurLng);
        } catch (Exception ignored) {
        }
    }

    public class ServiceGoBinder extends Binder {
        public void setPosition(double lng, double lat, double alt) {
            isRouteSimulating = false;
            mLocHandler.removeMessages(HANDLER_MSG_ID);
            mCurLng = lng;
            mCurLat = lat;
            mCurAlt = alt;
            mHasPosition = true;
            mInjectionEnabled = true;
            ensureInjectionReady();
            saveLastPosition();
            mLocHandler.sendEmptyMessage(HANDLER_MSG_ID);
            if (mJoyStick != null) mJoyStick.setCurrentPosition(mCurLng, mCurLat, mCurAlt);
        }

        public void startRoute(List<double[]> routePoints, double speed, int loopCount, boolean speedFloat) {
            startRoute(routePoints, speed, loopCount, speedFloat, 0, 0);
        }

        public void startRoute(List<double[]> routePoints, double speed, int loopCount, boolean speedFloat,
                               double cadence, double strideLength) {
            if (routePoints == null || routePoints.isEmpty()) return;

            mRoutePoints = routePoints;
            if (cadence > 0 && strideLength > 0) {
                // 步频模式：平均速度 = 步频(步/分) / 60 * 步幅(米/步)
                mSpeed = cadence / 60.0 * strideLength;
            } else {
                mSpeed = speed;
            }
            mCadence = cadence;
            mStrideLength = strideLength;
            mStepAccumulator = 0;
            mTotalSteps = 0;
            mLastTickNanos = 0;
            mTargetLoopCount = loopCount;
            mCurrentLoopCount = 0;
            isSpeedFloat = speedFloat;

            mCurrentRouteIndex = 0;
            mDistanceTraveledInSegment = 0;

            mCurLng = routePoints.get(0)[0];
            mCurLat = routePoints.get(0)[1];
            mHasPosition = true;
            mInjectionEnabled = true;
            ensureInjectionReady();
            saveLastPosition();
            isRouteSimulating = true;
        }

        public void stopRoute() {
            isRouteSimulating = false;
            mLastTickNanos = 0;
        }

        public long getTotalSteps() {
            return mTotalSteps;
        }

        public boolean isSimulating() {
            return isRouteSimulating;
        }

        public double getCurrentSpeed() {
            return mSpeed;
        }

        public void setOnLocationUpdateListener(OnLocationUpdateListener listener) {
            mLocationUpdateListener = listener;
        }

        public double[] getCurrentPosition() {
            return new double[]{mCurLng, mCurLat};
        }

        public boolean hasPosition() {
            return mHasPosition;
        }

        /** 模拟定位注入状态：ok / 未开始 / 失败原因 */
        public String getMockStatusText() {
            if (!mInjectionEnabled) {
                return "未开始注入";
            }
            if (mLastProviderError != null) {
                return "注入失败：" + mLastProviderError;
            }
            if (!mHasPosition) {
                return "等待位置";
            }
            return "正常";
        }
    }
}