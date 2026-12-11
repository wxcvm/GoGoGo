package com.laoba.multitool;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;

import com.laoba.multitool.utils.GoUtils;

import java.io.File;
import java.io.RandomAccessFile;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

/** 步数模拟（1.12.30：每 App 独立进度 + 快速/真实步频双模式） */
public class StepSimActivity extends BaseActivity {
    /** 进程级服务缓存：Activity 重建也能拿到已绑定的服务 */
    private static volatile XposedService sService;

    /** 模块状态文件所在的目标 App（与 xposed/StepSimModule 保持一致） */
    private static final String[] TARGETS = {
            "com.tencent.mm",
            "com.eg.android.AlipayGphone",
            "com.lptiyu.tanke",
            "com.zjwh.android_wh_physicalfitness"
    };

    private CheckBox mCbEnabled;
    private CheckBox mCbQuick;
    private EditText mEtDirect;
    private EditText mEtCalib;
    private EditText mEtRamp;
    private EditText mEtMin;
    private EditText mEtMax;
    private TextView mTvStatus;
    private volatile XposedService mService;
    private final Handler mUi = new Handler(Looper.getMainLooper());
    private int mRetry;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_step_sim);

        ActionBar bar = getSupportActionBar();
        if (bar != null) {
            bar.setDisplayHomeAsUpEnabled(true);
            bar.setTitle("步数模拟");
        }

        mCbEnabled = findViewById(R.id.cb_step_enabled);
        mCbQuick = findViewById(R.id.cb_step_quick);
        mEtDirect = findViewById(R.id.et_step_direct);
        mEtCalib = findViewById(R.id.et_step_calib);
        mEtRamp = findViewById(R.id.et_step_ramp);
        mEtMin = findViewById(R.id.et_step_min);
        mEtMax = findViewById(R.id.et_step_max);
        mTvStatus = findViewById(R.id.tv_step_status);

        Button save = findViewById(R.id.btn_step_save);
        Button calib = findViewById(R.id.btn_step_calib);
        Button stop = findViewById(R.id.btn_step_stop);
        Button restart = findViewById(R.id.btn_step_restart);
        Button reset = findViewById(R.id.btn_step_reset);
        Button scope = findViewById(R.id.btn_step_scope);

        SharedPreferences local = prefs();
        mCbEnabled.setChecked(local.getBoolean("enabled", false));
        mCbQuick.setChecked(local.getBoolean("quick_ramp", true));
        mEtDirect.setText(String.valueOf(local.getInt("direct_steps", 20000)));
        mEtRamp.setText(String.valueOf(local.getInt("ramp_per_min", 3000)));
        mEtCalib.setText(String.valueOf(local.getInt("calib_display", 0)));
        mEtMin.setText(String.valueOf(local.getInt("cadence_min", 165)));
        mEtMax.setText(String.valueOf(local.getInt("cadence_max", 180)));

        save.setOnClickListener(v -> save());
        calib.setOnClickListener(v -> calibrate());
        stop.setOnClickListener(v -> stop());
        restart.setOnClickListener(v -> restartTargets());
        reset.setOnClickListener(v -> resetRamp());
        scope.setOnClickListener(v -> requestScope());

        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override
            public void onServiceBind(XposedService service) {
                sService = service;
                mService = service;
                pushRemote();
                runOnUiThread(() -> refreshStatus(true));
            }

            @Override
            public void onServiceDied(XposedService service) {
                sService = null;
                mService = null;
                runOnUiThread(() -> refreshStatus(false));
            }
        });

        mService = sService;
        refreshStatus(sService != null);
        if (sService == null) {
            // 框架 binder 可能比 Activity 晚到，短时轮询兜底
            mRetry = 0;
            mUi.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (sService != null) {
                        mService = sService;
                        pushRemote();
                        refreshStatus(true);
                        return;
                    }
                    if (mRetry++ < 15) {
                        mUi.postDelayed(this, 200);
                    }
                }
            }, 200);
        }
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(StepConfigProvider.PREFS, Context.MODE_PRIVATE);
    }

    /** 本地直连通道始终可用：模块进程通过 StepConfigProvider 读取下方配置 */
    private void refreshStatus(boolean bound) {
        boolean enabled = prefs().getBoolean("enabled", false);
        boolean quick = prefs().getBoolean("quick_ramp", true);
        int target = prefs().getInt("direct_steps", 20000);
        int ramp = prefs().getInt("ramp_per_min", 3000);
        int min = prefs().getInt("cadence_min", 165);
        int max = prefs().getInt("cadence_max", 180);
        String channel = bound ? "LSPosed 已连接" : "本地直连（Provider）已生效";
        String mode = quick ? ("快速 " + ramp + " 步/分") : ("真实步频 " + min + "~" + max + " 步/分");
        String progress = readProgress();
        mTvStatus.setText(channel + " · 模块" + (enabled ? "已启用" : "已停止")
                + " · 目标 " + target + " 步 · " + mode + "\n"
                + (progress.isEmpty() ? "进度：暂无记录（目标 App 未重启或未涨步）" : "进度：" + progress) + "\n"
                + "保存后约 1 秒生效；到目标自动停，改大目标会自动续跑");
        mTvStatus.setTextColor(enabled ? 0xFF1B7E3C : 0xFFB3261E);
    }

    /** 模块通过 StepConfigProvider 回传的进度：progress_<pkg> = day|injected|target */
    private String readProgress() {
        StringBuilder sb = new StringBuilder();
        SharedPreferences sp = prefs();
        for (String p : TARGETS) {
            String raw = sp.getString("progress_" + p, null);
            if (raw == null) {
                continue;
            }
            String[] q = raw.split("\\|");
            if (q.length < 3) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("  ");
            }
            sb.append(shortName(p)).append(' ').append(q[1]).append('/').append(q[2]);
        }
        return sb.toString();
    }

    private String shortName(String pkg) {
        if ("com.tencent.mm".equals(pkg)) return "微信";
        if ("com.eg.android.AlipayGphone".equals(pkg)) return "支付宝";
        if ("com.lptiyu.tanke".equals(pkg)) return "乐跑";
        if ("com.zjwh.android_wh_physicalfitness".equals(pkg)) return "健康跑";
        return pkg;
    }

    private void save() {
        int min, max, target, ramp;
        try {
            min = Integer.parseInt(mEtMin.getText().toString().trim());
            max = Integer.parseInt(mEtMax.getText().toString().trim());
            target = Integer.parseInt(mEtDirect.getText().toString().trim());
            ramp = Integer.parseInt(mEtRamp.getText().toString().trim());
        } catch (Exception e) {
            GoUtils.DisplayToast(this, "请输入数字");
            return;
        }
        if (target < 0 || target > 200000) {
            GoUtils.DisplayToast(this, "目标需在 0~200000");
            return;
        }
        if (min < 30) min = 30;
        if (min > 240) min = 240;
        if (max <= min) max = min + 10;
        if (max > 240) max = 240;
        if (ramp < 60) ramp = 60;
        if (ramp > 6000) ramp = 6000;

        boolean enabled = mCbEnabled.isChecked();
        boolean quick = mCbQuick.isChecked();
        prefs().edit()
                .putBoolean("enabled", enabled)
                .putBoolean("direct_mode", true)
                .putBoolean("quick_ramp", quick)
                .putInt("direct_steps", target)
                .putInt("ramp_per_min", ramp)
                .putInt("cadence_min", min)
                .putInt("cadence_max", max)
                .apply();
        mEtMin.setText(String.valueOf(min));
        mEtMax.setText(String.valueOf(max));
        mEtRamp.setText(String.valueOf(ramp));

        pushRemote();
        refreshStatus(mService != null);
        GoUtils.DisplayToast(this, enabled
                ? "已保存：目标 " + target + " 步，重启目标 App 后开始"
                : "已保存：模块已关闭");
    }

    private boolean pushRemote() {        XposedService service = mService != null ? mService : sService;
        if (service == null) {
            return false;
        }
        try {
            SharedPreferences local = prefs();
            service.getRemotePreferences(StepConfigProvider.PREFS)
                    .edit()
                    .putBoolean("enabled", local.getBoolean("enabled", false))
                    .putBoolean("direct_mode", local.getBoolean("direct_mode", true))
                    .putBoolean("quick_ramp", local.getBoolean("quick_ramp", true))
                    .putInt("direct_steps", local.getInt("direct_steps", 20000))
                    .putInt("ramp_per_min", local.getInt("ramp_per_min", 3000))
                    .putInt("cadence_min", local.getInt("cadence_min", 165))
                    .putInt("cadence_max", local.getInt("cadence_max", 180))
                    .putInt("calib_display", local.getInt("calib_display", 0))
                    .putInt("calib_token", local.getInt("calib_token", 0))
                    .apply();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void stop() {
        prefs().edit().putBoolean("enabled", false).apply();
        mCbEnabled.setChecked(false);
        pushRemote();
        refreshStatus(mService != null);
        GoUtils.DisplayToast(this, "已停止：目标 App 不再涨步");
    }

    /** 按微信当前显示值校准，扣掉已经显示过的步数，避免继续超目标 */
    private void calibrate() {
        int display;
        try {
            display = Integer.parseInt(mEtCalib.getText().toString().trim());
        } catch (Exception e) {
            GoUtils.DisplayToast(this, "请输入微信运动当前显示的步数");
            return;
        }
        if (display < 0 || display > 200000) {
            GoUtils.DisplayToast(this, "数值需在 0~200000");
            return;
        }
        int token = prefs().getInt("calib_token", 0) + 1;
        prefs().edit()
                .putInt("calib_display", display)
                .putInt("calib_token", token)
                .apply();
        pushRemote();
        GoUtils.DisplayToast(this, "已校准：显示 " + display + " 步，1 秒内生效");
    }

    /** 重启所有目标 App，让模块重新读取配置与进度 */
    private void restartTargets() {
        StringBuilder cmd = new StringBuilder();
        for (String p : TARGETS) {
            cmd.append("am force-stop ").append(p).append("; ");
        }
        cmd.append("sleep 1; ");
        cmd.append("monkey -p com.tencent.mm -c android.intent.category.LAUNCHER 1");
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd.toString()});
            p.waitFor();
            GoUtils.DisplayToast(this, "已重启微信/支付宝/乐跑");
        } catch (Throwable t) {
            GoUtils.DisplayToast(this, "重启失败：" + t);
        }
    }

    private void resetRamp() {
        // 不依赖 root 删目标 App 私有目录：递增 reset_token，模块下次读到就清零重来
        int token = prefs().getInt("reset_token", 0) + 1;
        prefs().edit().putInt("reset_token", token).apply();
        try {
            File f = new File(getExternalFilesDir(null), "step_progress.txt");
            if (f.exists()) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        } catch (Throwable ignored) {
        }
        pushRemote();
        GoUtils.DisplayToast(this, "已重置（token=" + token + "），重启目标 App 后从 0 开始");
        restartTargets();
    }

    private void requestScope() {
        XposedService service = mService != null ? mService : sService;
        if (service == null) {
            GoUtils.DisplayToast(this, "框架服务未就绪，作用域请在 LSPosed 管理器里勾选");
            return;
        }
        try {
            service.requestScope(java.util.Arrays.asList(TARGETS), null);
            GoUtils.DisplayToast(this, "已申请作用域");
        } catch (Throwable t) {
            GoUtils.DisplayToast(this, "申请失败：" + t);
        }
    }
}
