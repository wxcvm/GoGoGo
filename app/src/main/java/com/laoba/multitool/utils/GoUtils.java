package com.laoba.multitool.utils;

import android.annotation.SuppressLint;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.location.Criteria;
import android.location.LocationManager;
import android.location.provider.ProviderProperties;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.nfc.NfcAdapter;
import android.os.Build;
import android.os.CountDownTimer;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class GoUtils {
    public static boolean isDeveloperOptionsEnabled(Context context) {
        return Settings.Global.getInt(
                context.getContentResolver(),
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0
        ) == 1;
    }

    // WIFI是否可用
    public static boolean isWifiConnected(Context context) {
        // 从 API 29 开始，NetworkInfo 被标记为过时，这里更换新方法
        ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network nw = connectivityManager.getActiveNetwork();
        if (nw == null) {
            return false;
        }
        NetworkCapabilities actNw = connectivityManager.getNetworkCapabilities(nw);
        return actNw != null && (actNw.hasTransport(NetworkCapabilities.TRANSPORT_WIFI));
    }

    public static boolean isWifiEnabled(Context context) {
        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        return wifiManager.isWifiEnabled();
    }

    //MOBILE网络是否可用
    public static boolean isMobileConnected(Context context) {
        // 从 API 29 开始，NetworkInfo 被标记为过时，这里更换新方法
        ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network nw = connectivityManager.getActiveNetwork();
        if (nw == null) {
            return false;
        }
        NetworkCapabilities actNw = connectivityManager.getNetworkCapabilities(nw);
        return actNw != null && (actNw.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR));
    }

    // 断是否有网络连接，但是如果该连接的网络无法上网，也会返回true
    public static boolean isNetworkConnected(Context context) {
        // 从 API 29 开始，NetworkInfo 被标记为过时，这里更换新方法
        ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network nw = connectivityManager.getActiveNetwork();
        if (nw == null) return false;
        NetworkCapabilities actNw = connectivityManager.getNetworkCapabilities(nw);
        return actNw != null && (actNw.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || actNw.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) || actNw.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) || actNw.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH));
    }

    //网络是否可用
    public static boolean isNetworkAvailable(Context context) {
        return ((isWifiConnected(context) || isMobileConnected(context)) && isNetworkConnected(context));
    }

    //判断GPS是否打开
    public static  boolean isGpsOpened(Context context) {
        LocationManager locationManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
    }

    /**
     * 判断是否已被系统选为“模拟位置信息应用”。
     * 优先用 AppOps（可靠且无副作用），取不到时回退到 addTestProvider 探测。
     */
    public static boolean isAllowMockLocation(Context context) {
        try {
            AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
            if (appOps != null) {
                int mode = appOps.checkOpNoThrow("android:mock_location",
                        Process.myUid(), context.getPackageName());
                if (mode == AppOpsManager.MODE_ALLOWED) {
                    return true;
                }
                if (mode == AppOpsManager.MODE_ERRORED) {
                    return false;
                }
            }
        } catch (Exception ignored) {
        }
        return canAddTestProvider(context);
    }

    @SuppressLint("wrongconstant")
    private static boolean canAddTestProvider(Context context) {
        LocationManager locationManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (locationManager == null) {
            return false;
        }
        boolean canMock = false;
        try {
            // 清理可能残留的测试 Provider，避免 IllegalArgumentException 误判
            try {
                locationManager.setTestProviderEnabled(LocationManager.GPS_PROVIDER, false);
            } catch (Exception ignored) {
            }
            try {
                locationManager.removeTestProvider(LocationManager.GPS_PROVIDER);
            } catch (Exception ignored) {
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                locationManager.addTestProvider(LocationManager.GPS_PROVIDER, false, true, false,
                        false, true, true, true, ProviderProperties.POWER_USAGE_HIGH, ProviderProperties.ACCURACY_FINE);
            } else {
                locationManager.addTestProvider(LocationManager.GPS_PROVIDER, false, true, false,
                        false, true, true, true, Criteria.POWER_HIGH, Criteria.ACCURACY_FINE);
            }
            canMock = true;
        } catch (SecurityException e) {
            canMock = false;
        } catch (Exception e) {
            // Provider 已存在等非权限异常：按已授权处理，避免误报
            canMock = true;
        } finally {
            try {
                locationManager.setTestProviderEnabled(LocationManager.GPS_PROVIDER, false);
            } catch (Exception ignored) {
            }
            try {
                locationManager.removeTestProvider(LocationManager.GPS_PROVIDER);
            } catch (Exception ignored) {
            }
        }
        return canMock;
    }

    /**
     * [获取应用程序版本名称]
     * @param context context
     * @return 当前应用的版本名称
     */
    public static synchronized String getVersionName(Context context) {
        try {
            PackageManager packageManager = context.getPackageManager();

            PackageInfo packageInfo = packageManager.getPackageInfo(
                    context.getPackageName(), 0);

            return packageInfo.versionName;

        } catch (Exception e) {
            e.printStackTrace();
        }

        return null;
    }

    /**
     * 获取App的名称
     * @param context 上下文
     * @return 名称
     */
    public static String getAppName(Context context) {
        PackageManager pm = context.getPackageManager();
        //获取包信息
        try {
            PackageInfo packageInfo = pm.getPackageInfo(context.getPackageName(), 0);
            ApplicationInfo applicationInfo = packageInfo.applicationInfo;
            int labelRes = applicationInfo.labelRes;
            return context.getResources().getString(labelRes);
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }

        return null;
    }

    public static  String timeStamp2Date(String seconds) {
        if (seconds == null || seconds.isEmpty() || seconds.equals("null")) {
            return "";
        }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());

        return sdf.format(new Date(Long.parseLong(seconds + "000")));
    }

    //提醒开启位置模拟的弹框
    public static  void showEnableMockLocationDialog(Context context) {
        new AlertDialog.Builder(context)
                .setTitle("启用位置模拟")//这里是表头的内容
                .setMessage("请在\"开发者选项→选择模拟位置信息应用\"中进行设置")//这里是中间显示的具体信息
                .setPositiveButton("设置",(dialog, which) -> {
                    try {
                        Intent intent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(intent);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                })
                .setNegativeButton("取消",(dialog, which) -> {
                })
                .show();
    }

    //提醒开启悬浮窗的弹框
    public static  void showEnableFloatWindowDialog(Context context) {
        new AlertDialog.Builder(context)
                .setTitle("启用悬浮窗")//这里是表头的内容
                .setMessage("为了模拟定位的稳定性，建议开启\"显示悬浮窗\"选项")//这里是中间显示的具体信息
                .setPositiveButton("设置",(dialog, which) -> {
                    try {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.getPackageName()));
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(intent);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                })
                .setNegativeButton("取消", (dialog, which) -> {

                })
                .show();
    }

    //显示开启GPS的提示
    public static  void showEnableGpsDialog(Context context) {
        new AlertDialog.Builder(context)
                .setTitle("启用定位服务")//这里是表头的内容
                .setMessage("是否开启 GPS 定位服务?")//这里是中间显示的具体信息
                .setPositiveButton("确定",(dialog, which) -> {
                    try {
                        Intent intent = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
                        context.startActivity(intent);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                })
                .setNegativeButton("取消",(dialog, which) -> {

                })
                .show();
    }

    // 提醒开启位置模拟的弹框
    public static  void showDisableWifiDialog(Context context) {
        new AlertDialog.Builder(context)
                .setTitle("警告")
                .setMessage("开启 WIFI 后（即使没有连接热点）将导致定位闪回真实位置。建议关闭 WIFI，使用移动流量进行游戏！")
                .setPositiveButton("去关闭",(dialog, which) -> {
                    try {
                        Intent intent = new Intent(Settings.ACTION_WIFI_SETTINGS);
                        context.startActivity(intent);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                })
                .setNegativeButton("忽略",(dialog, which) -> {
                })
                .show();
    }

    /**
     * 获取实际使用的百度 AK：
     * 优先用设置里用户自己填写的 setting_map_key，其次用编译期 BuildConfig.MAPS_API_KEY。
     * 注意：必须在 SDKInitializer.initialize() 之前调用（GoApplication 启动时）。
     */
    public static String getBaiduAk(Context context) {
        try {
            String ak = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
                    .getString("setting_map_key", "");
            if (ak != null) {
                ak = ak.trim();
                if (ak.length() > 10 && !ak.contains("YOUR_API_KEY")) {
                    return ak;
                }
            }
        } catch (Exception ignored) {
        }
        return com.laoba.multitool.BuildConfig.MAPS_API_KEY;
    }

    /* ============================== NFC 自动开启 ============================== */
    public static final int NFC_UNSUPPORTED = -1;      // 设备不支持 NFC
    public static final int NFC_ALREADY_ON = 0;        // 已经开启
    public static final int NFC_ENABLED = 1;           // 本次成功开启
    public static final int NFC_NEED_PERMISSION = 2;   // 缺少 WRITE_SECURE_SETTINGS
    public static final int NFC_FAILED = 3;            // 调用失败（ROM 限制/隐藏 API）

    /**
     * 若 NFC 未开启则尝试自动开启。
     * NfcAdapter.enable() 是公开 API 中未暴露的隐藏方法，需要 WRITE_SECURE_SETTINGS 权限
     * （signature|privileged|development，可用 adb shell pm grant 授予），因此这里用反射调用，
     * 并在失败时返回状态让上层引导用户（打开系统 NFC 设置或去 adb 授权）。
     */
    public static int enableNfcIfDisabled(Context context) {
        try {
            NfcAdapter adapter = (NfcAdapter) context.getSystemService(Context.NFC_SERVICE);
            if (adapter == null) {
                return NFC_UNSUPPORTED;
            }
            if (adapter.isEnabled()) {
                return NFC_ALREADY_ON;
            }
            if (context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                    != PackageManager.PERMISSION_GRANTED) {
                return NFC_NEED_PERMISSION;
            }
            Method enable = NfcAdapter.class.getMethod("enable");
            Object ret = enable.invoke(adapter);
            if ((ret instanceof Boolean && (Boolean) ret) || adapter.isEnabled()) {
                return NFC_ENABLED;
            }
            return NFC_FAILED;
        } catch (SecurityException e) {
            return NFC_NEED_PERMISSION;
        } catch (Exception e) {
            return NFC_FAILED;
        }
    }

    /** NFC 硬件是否支持 */
    public static boolean isNfcSupported(Context context) {
        try {
            return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_NFC);
        } catch (Exception e) {
            return false;
        }
    }

    /** NFC 当前是否已开启（部分 ROM 上 NfcAdapter.isEnabled 与系统开关不一致，做兜底） */
    public static boolean isNfcEnabled(Context context) {
        try {
            NfcAdapter adapter = (NfcAdapter) context.getSystemService(Context.NFC_SERVICE);
            if (adapter != null && adapter.isEnabled()) {
                return true;
            }
        } catch (Exception ignored) {
        }
        try {
            // 部分机型/新系统上开关状态在 Settings 里，避免“NFC 明明开着还弹窗”
            int global = android.provider.Settings.Global.getInt(
                    context.getContentResolver(), "nfc_on", -1);
            if (global == 1) {
                return true;
            }
        } catch (Exception ignored) {
        }
        try {
            int secure = android.provider.Settings.Secure.getInt(
                    context.getContentResolver(), "nfc_on", -1);
            if (secure == 1) {
                return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    /** 是否已通过 adb 授予 WRITE_SECURE_SETTINGS */
    public static boolean hasWriteSecureSettings(Context context) {
        return context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Android 是否声明了 WRITE_SECURE_SETTINGS（ADB 精简版不声明） */
    public static boolean isWriteSecureSettingsDeclared(Context context) {
        try {
            android.content.pm.PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), android.content.pm.PackageManager.GET_PERMISSIONS);
            String[] perms = info.requestedPermissions;
            if (perms != null) {
                for (String p : perms) {
                    if ("android.permission.WRITE_SECURE_SETTINGS".equals(p)) {
                        return true;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    /** 自动开启 NFC 的 adb 命令：声明了权限用 pm grant，否则用 svc 切系统开关 */
    public static String getNfcGrantCommand(Context context) {
        if (isWriteSecureSettingsDeclared(context)) {
            return "adb shell pm grant " + context.getPackageName()
                    + " android.permission.WRITE_SECURE_SETTINGS";
        }
        return "adb shell svc nfc enable   # 部分机型有效；失败请手动打开 NFC 开关";
    }

    /** 模拟位置的 adb 授权命令（无需声明 ACCESS_MOCK_LOCATION） */
    public static String getMockLocationAdbCommand(Context context) {
        return "adb shell appops set " + context.getPackageName()
                + " android:mock_location allow";
    }

    /** 打开系统 NFC 设置页 */
    public static boolean openNfcSettings(Context context) {
        try {
            Intent intent = new Intent(Settings.ACTION_NFC_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ===================== root 便捷授权 =====================

    private static Boolean sHasRoot = null;

    /** 是否有 root（su 可用，结果缓存避免每次 su 弹窗） */
    public static boolean hasRoot() {
        if (sHasRoot != null) {
            return sHasRoot;
        }
        java.lang.Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            sHasRoot = process.waitFor() == 0;
        } catch (Exception e) {
            sHasRoot = false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
        return sHasRoot;
    }

    /** 执行 root shell 命令 */
    public static boolean runRootCommand(String command) {
        java.lang.Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
            return process.waitFor() == 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    /** root 授权模拟位置（appops），返回是否已生效 */
    public static boolean grantMockLocationViaRoot(Context context) {
        if (isAllowMockLocation(context)) {
            return true;
        }
        if (!hasRoot()) {
            return false;
        }
        runRootCommand("appops set " + context.getPackageName() + " android:mock_location allow");
        return isAllowMockLocation(context);
    }

    /** root 授予 WRITE_SECURE_SETTINGS（仅 normal 版声明了该权限时有效） */
    public static boolean grantWriteSecureSettingsViaRoot(Context context) {
        if (!isWriteSecureSettingsDeclared(context)) {
            return false;
        }
        if (hasWriteSecureSettings(context)) {
            return true;
        }
        if (!hasRoot()) {
            return false;
        }
        runRootCommand("pm grant " + context.getPackageName()
                + " android.permission.WRITE_SECURE_SETTINGS");
        return hasWriteSecureSettings(context);
    }

    /** root 打开 NFC（svc nfc enable，部分机型可用） */
    public static boolean enableNfcViaRoot(Context context) {
        if (isNfcEnabled(context)) {
            return true;
        }
        if (!hasRoot()) {
            return false;
        }
        runRootCommand("svc nfc enable");
        return isNfcEnabled(context);
    }

    public static  void DisplayToast(Context context, String str) {
        Toast toast = Toast.makeText(context, str, Toast.LENGTH_LONG);
        toast.setGravity(Gravity.TOP, 0, 100);
        toast.show();
    }

    /* 计数器类 */
    public static class TimeCount extends CountDownTimer {
        private TimeCountListener mListener;

        public TimeCount(long millisInFuture, long countDownInterval) {
            super(millisInFuture, countDownInterval);//参数依次为总时长,和计时的时间间隔
        }

        @Override
        public void onFinish() {//计时完毕时触发
            mListener.onFinish();
        }

        @Override
        public void onTick(long millisUntilFinished) { //计时过程显示
            mListener.onTick(millisUntilFinished);
        }

        public void setListener(TimeCountListener mListener) {
            this.mListener = mListener;
        }

        public interface TimeCountListener {
            void onTick(long millisUntilFinished);
            void onFinish();
        }
    }
}