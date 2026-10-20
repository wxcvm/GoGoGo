package com.laoba.multitool;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;

import com.baidu.mapapi.map.BaiduMap;
import com.baidu.mapapi.map.BitmapDescriptor;
import com.baidu.mapapi.map.BitmapDescriptorFactory;
import com.baidu.mapapi.map.MapStatusUpdateFactory;
import com.baidu.mapapi.map.MapView;
import com.baidu.mapapi.map.MarkerOptions;
import com.baidu.mapapi.map.OverlayOptions;
import com.baidu.mapapi.map.PolylineOptions;
import com.baidu.mapapi.model.LatLng;
import com.laoba.multitool.database.DataBaseRoute;
import com.laoba.multitool.service.ServiceGo;
import com.laoba.multitool.utils.GoUtils;
import com.laoba.multitool.utils.MapUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RouteRunActivity extends BaseActivity {
    private MapView mMapView;
    private BaiduMap mBaiduMap;
    private TextView mTvRouteName;
    private EditText mEtSpeed;
    private EditText mEtCadence;
    private EditText mEtStride;
    private EditText mEtLoopCount;
    private TextView mTvRunStats;
    private Button mBtnToggle;
    private CheckBox mCbSpeedFloat;
    private CheckBox mCbCadenceMode;
    private CheckBox mCbPaceMode;
    private EditText mEtPace;

    private DataBaseRoute mDb;
    private List<LatLng> mCurrentRoutePoints = new ArrayList<>();
    private boolean isSimulating = false;

    private ServiceGo.ServiceGoBinder mServiceBinder;
    private boolean isBound = false;

    // 本次模拟的参数，用于统计显示
    private double mCurrentCadence = 0;
    private double mCurrentStride = 0;
    private double mCurrentSpeed = 0;
    private long mSimStartMs = 0;

    private final Handler mStatsHandler = new Handler(Looper.getMainLooper());
    private final Runnable mStatsRunnable = new Runnable() {
        @Override
        public void run() {
            updateStats();
            if (isSimulating) {
                mStatsHandler.postDelayed(this, 1000);
            }
        }
    };

    private final ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            mServiceBinder = (ServiceGo.ServiceGoBinder) service;
            isBound = true;
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mServiceBinder = null;
            isBound = false;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_route_run);

        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setTitle("路线模拟");
        }

        mDb = new DataBaseRoute(this);
        initView();
        initMap();
        bindGoService();
    }

    private void initView() {
        mTvRouteName = findViewById(R.id.tv_current_route);
        mEtSpeed = findViewById(R.id.et_run_speed);
        mEtCadence = findViewById(R.id.et_cadence);
        mEtStride = findViewById(R.id.et_stride);
        mEtLoopCount = findViewById(R.id.et_loop_count);
        mTvRunStats = findViewById(R.id.tv_run_stats);
        mCbSpeedFloat = findViewById(R.id.cb_speed_float);
        mCbCadenceMode = findViewById(R.id.cb_cadence_mode);
        mCbPaceMode = findViewById(R.id.cb_pace_mode);
        mEtPace = findViewById(R.id.et_pace);
        mBtnToggle = findViewById(R.id.btn_run_toggle);
        Button btnLoad = findViewById(R.id.btn_run_load);

        // 步频模式下由步频/步幅换算速度，速度输入框只读展示
        findViewById(R.id.btn_preset_walk).setOnClickListener(v -> applyPreset(110, 0.62));
        findViewById(R.id.btn_preset_jog).setOnClickListener(v -> applyPreset(160, 0.75));
        findViewById(R.id.btn_preset_run).setOnClickListener(v -> applyPreset(180, 0.92));

        mEtCadence.setEnabled(false);
        mEtStride.setEnabled(false);
        mEtPace.setEnabled(false);
        mCbCadenceMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            mEtCadence.setEnabled(isChecked);
            mEtStride.setEnabled(isChecked);
            mEtSpeed.setEnabled(!isChecked && !mCbPaceMode.isChecked());
            if (isChecked) {
                if (mCbPaceMode.isChecked()) {
                    mCbPaceMode.setChecked(false);
                }
                updateSpeedFromCadence();
            }
        });
        mCbPaceMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            mEtPace.setEnabled(isChecked);
            mEtSpeed.setEnabled(!isChecked && !mCbCadenceMode.isChecked());
            if (isChecked) {
                if (mCbCadenceMode.isChecked()) {
                    mCbCadenceMode.setChecked(false);
                }
                updateSpeedFromPace();
            }
        });

        btnLoad.setOnClickListener(v -> showRouteList());
        mBtnToggle.setOnClickListener(v -> toggleSimulation());
    }

    private void initMap() {
        mMapView = findViewById(R.id.map_run);
        mMapView.showZoomControls(false);
        mBaiduMap = mMapView.getMap();
        // 模拟页面不需要自己定位，只需要显示路线
    }

    private void showRouteList() {
        if (isSimulating) {
            GoUtils.DisplayToast(this, "请先停止模拟");
            return;
        }

        List<DataBaseRoute.RouteInfo> routes = mDb.getAllRoutes();
        if (routes.isEmpty()) {
            GoUtils.DisplayToast(this, "暂无保存的路线，请先去绘制");
            return;
        }

        String[] names = new String[routes.size()];
        for (int i = 0; i < routes.size(); i++) {
            names[i] = routes.get(i).name;
        }

        new AlertDialog.Builder(this)
                .setTitle("选择路线")
                .setItems(names, (dialog, which) -> loadRoute(routes.get(which)))
                .show();
    }

    private void loadRoute(DataBaseRoute.RouteInfo route) {
        try {
            mCurrentRoutePoints.clear();
            mBaiduMap.clear();

            JSONArray ja = new JSONArray(route.pointsJson);
            for (int i = 0; i < ja.length(); i++) {
                JSONObject jo = ja.getJSONObject(i);
                mCurrentRoutePoints.add(new LatLng(jo.getDouble("lat"), jo.getDouble("lng")));
            }

            drawRouteOnMap();
            mTvRouteName.setText("当前路线: " + route.name);
            mTvRunStats.setText(String.format(Locale.US, "单圈约 %.1f 米", computeRouteDistanceMeters()));

            // 移动视角到起点
            if (!mCurrentRoutePoints.isEmpty()) {
                mBaiduMap.animateMapStatus(MapStatusUpdateFactory.newLatLngZoom(mCurrentRoutePoints.get(0), 16.0f));
            }
        } catch (Exception e) {
            e.printStackTrace();
            GoUtils.DisplayToast(this, "路线解析失败");
        }
    }

    private void drawRouteOnMap() {
        if (mCurrentRoutePoints.size() < 2) return;

        // 起点和终点画个标记
        BitmapDescriptor bitmap = getBitmapFromDrawable(R.drawable.icon_gcoding);
        if (bitmap != null) {
            mBaiduMap.addOverlay(new MarkerOptions().position(mCurrentRoutePoints.get(0)).icon(bitmap));
            mBaiduMap.addOverlay(new MarkerOptions().position(mCurrentRoutePoints.get(mCurrentRoutePoints.size() - 1)).icon(bitmap));
        }

        OverlayOptions polyline = new PolylineOptions()
                .points(mCurrentRoutePoints)
                .width(10)
                .color(0xAA0000FF); // 蓝色路线
        mBaiduMap.addOverlay(polyline);
    }

    private void toggleSimulation() {
        if (mCurrentRoutePoints.size() < 2) {
            GoUtils.DisplayToast(this, "请先选择一条有效路线");
            return;
        }
        if (!isBound || mServiceBinder == null) {
            GoUtils.DisplayToast(this, "服务未连接");
            bindGoService();
            return;
        }

        if (isSimulating) {
            mServiceBinder.stopRoute();
            isSimulating = false;
            mBtnToggle.setText("开始模拟");
            stopStats();
            stopService(new Intent(this, ServiceGo.class));
            return;
        }

        if (!GoUtils.isDeveloperOptionsEnabled(this)) {
            GoUtils.DisplayToast(this, getResources().getString(R.string.app_error_dev));
            return;
        }

        if (!GoUtils.isAllowMockLocation(this)) {
            showMockAuthDialog();
            return;
        }

        boolean useCadence = mCbCadenceMode.isChecked();
        boolean usePace = mCbPaceMode.isChecked();
        double speed;
        double cadence = 0;
        double stride = 0;
        try {
            if (usePace) {
                double pace = parseDouble(mEtPace, 5.30);
                if (pace < 2.0 || pace > 30.0) {
                    GoUtils.DisplayToast(this, "配速需在 2~30 分钟/公里之间");
                    return;
                }
                speed = 1000.0 / (pace * 60.0);
                stride = parseDouble(mEtStride, 0.75);
                if (stride < 0.2 || stride > 2.0) {
                    stride = 0.75;
                }
                cadence = speed / stride * 60.0;
                mEtSpeed.setText(String.format(Locale.US, "%.2f", speed));
                mEtCadence.setText(String.format(Locale.US, "%.0f", cadence));
                mEtStride.setText(String.format(Locale.US, "%.2f", stride));
            } else if (useCadence) {
                cadence = parseDouble(mEtCadence, 180);
                stride = parseDouble(mEtStride, 0.65);
                if (cadence < 30 || cadence > 300) {
                    GoUtils.DisplayToast(this, "步频需在 30~300 步/分之间");
                    return;
                }
                if (stride < 0.2 || stride > 2.0) {
                    GoUtils.DisplayToast(this, "步幅需在 0.2~2.0 米之间");
                    return;
                }
                speed = cadence / 60.0 * stride;
                mEtSpeed.setText(String.format(Locale.US, "%.2f", speed));
            } else {
                speed = parseDouble(mEtSpeed, 3.8);
                if (speed <= 0 || speed > 30) {
                    GoUtils.DisplayToast(this, "速度需在 0~30 m/s 之间");
                    return;
                }
                mEtSpeed.setText(String.format(Locale.US, "%.2f", speed));
            }

            int loopCount = parseInt(mEtLoopCount, 1);
            if (loopCount <= 0) loopCount = 1;

            boolean isFloat = mCbSpeedFloat != null && mCbSpeedFloat.isChecked();

            List<double[]> wgsPoints = new ArrayList<>();
            for (LatLng p : mCurrentRoutePoints) {
                wgsPoints.add(MapUtils.bd2wgs(p.longitude, p.latitude));
            }

            // 传给 Service：速度模式 cadence/stride 传 0；步频模式由 Service 按步累加
            mServiceBinder.startRoute(wgsPoints, speed, loopCount, isFloat, cadence, stride);

            mCurrentCadence = cadence;
            mCurrentStride = stride;
            mCurrentSpeed = speed;
            mSimStartMs = System.currentTimeMillis();
            isSimulating = true;
            mBtnToggle.setText("停止模拟");
            // 开始模拟后再把服务标记为 started，退出页面/息屏时模拟可继续
            startService(new Intent(this, ServiceGo.class));

            String tips;
            if (usePace) {
                double pace = parseDouble(mEtPace, 5.30);
                tips = String.format(Locale.US,
                        "开始模拟：配速 %.2f 分钟/公里（%.2f m/s，约 %.0f 步/分）、循环 %d 次",
                        pace, speed, cadence, loopCount);
            } else if (useCadence) {
                tips = String.format(Locale.US, "开始模拟：步频 %.0f 步/分、步幅 %.2f 米、速度 %.2f m/s、循环 %d 次",
                        cadence, stride, speed, loopCount);
            } else {
                tips = String.format(Locale.US, "开始模拟：速度 %.2f m/s、循环 %d 次", speed, loopCount);
            }
            GoUtils.DisplayToast(this, tips);
            startStats();
        } catch (NumberFormatException e) {
            GoUtils.DisplayToast(this, "输入有误，请检查数字格式");
        }
    }

    /** 未授权模拟位置时给出对应授权方式（normal 版选开发者选项，ADB 版用 appops 命令） */
    private void showMockAuthDialog() {
        final boolean declared = GoUtils.isWriteSecureSettingsDeclared(this);
        final String mockCmd = GoUtils.getMockLocationAdbCommand(this);
        String message = declared
                ? "还没有把本应用选为模拟位置应用。\n\n请打开 开发者选项 → 选择模拟位置信息应用 → 选中“老八 多功能版”，然后重试。"
                : "当前是 ADB 版，未声明模拟定位权限。\n\n请在电脑上执行一次：\n" + mockCmd
                + "\n\n执行后回到本页重试；如果失效可重新执行该命令。";
        new AlertDialog.Builder(this)
                .setTitle("模拟定位未授权")
                .setMessage(message)
                .setPositiveButton("复制命令", (d, w) -> {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("mock command", mockCmd));
                        GoUtils.DisplayToast(this, "命令已复制");
                    }
                })
                .setNeutralButton("开发者选项", (d, w) -> {
                    try {
                        startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
                    } catch (Exception e) {
                        GoUtils.DisplayToast(this, "无法打开开发者选项");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 运动模式预设：步频(步/分) + 步幅(米) */
    private void applyPreset(double cadence, double stride) {
        if (mCbPaceMode.isChecked()) {
            mCbPaceMode.setChecked(false);
        }
        mCbCadenceMode.setChecked(true);
        mEtCadence.setText(String.format(Locale.US, "%.0f", cadence));
        mEtStride.setText(String.format(Locale.US, "%.2f", stride));
        updateSpeedFromCadence();
    }

    private void updateSpeedFromPace() {
        try {
            double pace = parseDouble(mEtPace, 5.30);
            if (pace > 0) {
                mEtSpeed.setText(String.format(Locale.US, "%.2f", 1000.0 / (pace * 60.0)));
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private void updateSpeedFromCadence() {
        try {
            double cadence = parseDouble(mEtCadence, 180);
            double stride = parseDouble(mEtStride, 0.65);
            mEtSpeed.setText(String.format(Locale.US, "%.2f", cadence / 60.0 * stride));
        } catch (NumberFormatException ignored) {
        }
    }

    private void startStats() {
        mStatsHandler.removeCallbacks(mStatsRunnable);
        mStatsHandler.post(mStatsRunnable);
    }

    private void stopStats() {
        mStatsHandler.removeCallbacks(mStatsRunnable);
    }

    private void updateStats() {
        if (!isSimulating) {
            return;
        }
        if (!isBound || mServiceBinder == null) {
            // 服务被通知栏/系统停止
            isSimulating = false;
            mBtnToggle.setText("开始模拟");
            stopStats();
            return;
        }
        long steps = mServiceBinder.getTotalSteps();
        double elapsedSec = Math.max(0.0, (System.currentTimeMillis() - mSimStartMs) / 1000.0);
        // 以速度×时间作为距离/配速的权威值，避免步数累计抖动导致配速显示漂移
        double distance = elapsedSec * mCurrentSpeed;
        if (!mServiceBinder.isSimulating()) {
            // 路线跑完（或循环次数用尽），服务内部已停止
            isSimulating = false;
            mBtnToggle.setText("开始模拟");
            stopStats();
            mTvRunStats.setText(buildStatsText(steps, distance, elapsedSec));
            showSimulationSummary(steps, distance, elapsedSec);
            return;
        }
        mTvRunStats.setText(buildStatsText(steps, distance, elapsedSec));
    }

    /** 运动数据：步数/距离/时长/配速/卡路里/步频 */
    private String buildStatsText(long steps, double distanceMeters, double elapsedSec) {
        double kcal = distanceMeters / 1000.0 * 60.0;
        double avgCadence = mCurrentCadence > 0
                ? steps / Math.max(0.001, elapsedSec / 60.0) : 0;
        double speed = elapsedSec > 0.5 ? distanceMeters / elapsedSec : 0;
        String mockStatus = mServiceBinder == null ? "" : " | 定位注入: " + mServiceBinder.getMockStatusText();
        return String.format(Locale.US,
                "步数: %d 步 | 距离: %.0f 米 | 时长: %s | 配速: %s | 速度: %.2f m/s (%.1f km/h) | 约 %.0f 千卡 | 步频: %.0f 步/分%s",
                steps, distanceMeters, formatDuration(elapsedSec), formatPace(elapsedSec, distanceMeters),
                speed, speed * 3.6, kcal, avgCadence, mockStatus);
    }

    private String formatDuration(double sec) {
        int total = (int) Math.max(0, sec);
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60);
    }

    private String formatPace(double sec, double meters) {
        if (meters < 5) {
            return "--";
        }
        double minPerKm = (sec / 60.0) / (meters / 1000.0);
        int minutes = (int) minPerKm;
        int seconds = (int) Math.round((minPerKm - minutes) * 60);
        if (seconds == 60) {
            minutes++;
            seconds = 0;
        }
        return String.format(Locale.US, "%d'%02d\"", minutes, seconds);
    }

    private void showSimulationSummary(long steps, double distanceMeters, double elapsedSec) {
        if (isFinishing()) {
            return;
        }
        String message = "本次运动数据：\n\n"
                + buildStatsText(steps, distanceMeters, elapsedSec);
        new AlertDialog.Builder(this)
                .setTitle("运动完成")
                .setMessage(message)
                .setPositiveButton("知道了", null)
                .show();
    }

    private double computeRouteDistanceMeters() {
        double total = 0;
        float[] results = new float[1];
        for (int i = 1; i < mCurrentRoutePoints.size(); i++) {
            LatLng a = mCurrentRoutePoints.get(i - 1);
            LatLng b = mCurrentRoutePoints.get(i);
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, results);
            total += results[0];
        }
        return total;
    }

    private double parseDouble(EditText et, double def) throws NumberFormatException {
        if (et == null) return def;
        String s = et.getText().toString().trim();
        if (TextUtils.isEmpty(s)) return def;
        return Double.parseDouble(s);
    }

    private int parseInt(EditText et, int def) throws NumberFormatException {
        if (et == null) return def;
        String s = et.getText().toString().trim();
        if (TextUtils.isEmpty(s)) return def;
        return Integer.parseInt(s);
    }

    private BitmapDescriptor getBitmapFromDrawable(int resId) {
        android.graphics.drawable.Drawable drawable = androidx.core.content.ContextCompat.getDrawable(this, resId);
        if (drawable == null) return null;
        int width = (int) (30 * getResources().getDisplayMetrics().density);
        int height = (int) (30 * getResources().getDisplayMetrics().density);
        drawable.setBounds(0, 0, width, height);
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        drawable.draw(canvas);
        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }

    private void bindGoService() {
        Intent intent = new Intent(this, ServiceGo.class);
        // 只绑定，不 startService：未开始模拟前不保持定位注入，避免其他 App 检测到模拟定位在运行
        bindService(intent, mConnection, Context.BIND_AUTO_CREATE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mMapView != null) {
            mMapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mMapView != null) {
            mMapView.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopStats();
        if (!isSimulating) {
            // 未在模拟时退出页面，清掉服务，避免后台保持模拟定位
            stopService(new Intent(this, ServiceGo.class));
        }
        if (mMapView != null) {
            mMapView.onDestroy();
        }
        if (isBound) {
            unbindService(mConnection);
        }
    }
}
