package com.laoba.multitool;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.laoba.multitool.service.ServiceGo;
import com.laoba.multitool.utils.GoUtils;

/** 模拟状态页：一页看清各项是否生效，并提供 root 一键授权 */
public class MockStatusActivity extends AppCompatActivity {
    private TextView mTvStatus;
    private ServiceGo.ServiceGoBinder mBinder;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mRefreshTask = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            mHandler.postDelayed(this, 1000);
        }
    };
    private final ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            mBinder = (ServiceGo.ServiceGoBinder) service;
            refreshStatus();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mBinder = null;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mock_status);
        setTitle("模拟状态");
        mTvStatus = findViewById(R.id.tv_status);

        findViewById(R.id.btn_root_grant).setOnClickListener(v -> doRootGrant());
        findViewById(R.id.btn_copy_adb).setOnClickListener(v -> showAdbCommands());
        findViewById(R.id.btn_dev_options).setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
            } catch (Exception e) {
                GoUtils.DisplayToast(this, "无法打开开发者选项");
            }
        });
        findViewById(R.id.btn_app_details).setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        });
        findViewById(R.id.btn_refresh).setOnClickListener(v -> refreshStatus());
    }

    @Override
    protected void onStart() {
        super.onStart();
        bindService(new Intent(this, ServiceGo.class), mConnection, Context.BIND_AUTO_CREATE);
        mHandler.post(mRefreshTask);
    }

    @Override
    protected void onStop() {
        mHandler.removeCallbacks(mRefreshTask);
        try {
            unbindService(mConnection);
        } catch (Exception ignored) {
        }
        super.onStop();
    }

    private void refreshStatus() {
        if (mTvStatus == null || isFinishing()) {
            return;
        }
        boolean mock = GoUtils.isAllowMockLocation(this);
        boolean dev = GoUtils.isDeveloperOptionsEnabled(this);
        boolean nfcSupported = GoUtils.isNfcSupported(this);
        boolean nfc = GoUtils.isNfcEnabled(this);
        boolean declared = GoUtils.isWriteSecureSettingsDeclared(this);
        boolean wss = GoUtils.hasWriteSecureSettings(this);
        boolean root = GoUtils.hasRoot();
        String injection = mBinder == null ? "服务未连接" : mBinder.getMockStatusText();

        StringBuilder sb = new StringBuilder();
        sb.append("模拟定位授权：").append(mock ? "✅ 已授权" : "❌ 未授权").append("\n");
        sb.append("开发者选项：").append(dev ? "✅ 已开启" : "❌ 未开启").append("\n");
        sb.append("定位注入：").append(injection).append("\n\n");
        sb.append("NFC：").append(!nfcSupported ? "本机不支持" : (nfc ? "✅ 已开启" : "❌ 未开启")).append("\n");
        if (declared) {
            sb.append("NFC 自动开启权限：").append(wss ? "✅ 已授权" : "❌ 未授权（可点下方一键 root 授权）").append("\n");
        } else {
            sb.append("NFC 自动开启权限：ADB 版未声明（用 root/svc 或手动开 NFC）").append("\n");
        }
        sb.append("root：").append(root ? "✅ 可用（可一键授权）" : "❌ 不可用（只能用 ADB 命令）").append("\n\n");
        sb.append("LSPosed 步数模块：\n")
                .append("需在 LSPosed 管理器中启用“老八 多功能版”，并在作用域勾选目标运动 App；改完重启目标 App。\n");
        if (!mock) {
            sb.append("\n提示：如果装了 normal 版，请到“开发者选项 → 选择模拟位置信息应用”选中本应用；")
                    .append("adb 版可点下方一键 root 授权，或复制 ADB 命令执行。");
        }
        mTvStatus.setText(sb.toString());
    }

    private void doRootGrant() {
        if (!GoUtils.hasRoot()) {
            GoUtils.DisplayToast(this, "未检测到 root，请使用 ADB 命令");
            return;
        }
        new Thread(() -> {
            boolean mock = GoUtils.grantMockLocationViaRoot(this);
            boolean nfc = GoUtils.enableNfcViaRoot(this);
            boolean wss = GoUtils.grantWriteSecureSettingsViaRoot(this);
            runOnUiThread(() -> {
                String msg = "模拟位置：" + (mock ? "已授权" : "失败") + "\n"
                        + "NFC 权限：" + (wss ? "已授权" : (GoUtils.isWriteSecureSettingsDeclared(this) ? "未授权/失败" : "ADB 版无需"))
                        + "\nNFC 开关：" + (nfc ? "已开启" : "未开启/失败");
                new AlertDialog.Builder(this)
                        .setTitle("root 授权结果")
                        .setMessage(msg)
                        .setPositiveButton("好", null)
                        .show();
                refreshStatus();
            });
        }).start();
    }

    private void showAdbCommands() {
        final String mockCmd = GoUtils.getMockLocationAdbCommand(this);
        final String nfcCmd = GoUtils.getNfcGrantCommand(this);
        String message = "模拟位置：\n" + mockCmd + "\n\nNFC：\n" + nfcCmd;
        new AlertDialog.Builder(this)
                .setTitle("ADB 授权命令")
                .setMessage(message)
                .setPositiveButton("复制模拟定位命令", (d, w) -> copy(mockCmd))
                .setNeutralButton("复制 NFC 命令", (d, w) -> copy(nfcCmd))
                .setNegativeButton("关闭", null)
                .show();
    }

    private void copy(String text) {
        android.content.ClipboardManager cm =
                (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(android.content.ClipData.newPlainText("adb command", text));
            GoUtils.DisplayToast(this, "已复制");
        }
    }
}
