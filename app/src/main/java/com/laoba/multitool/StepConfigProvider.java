package com.laoba.multitool;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/**
 * 给 LSPosed 模块进程读取步数模拟配置的只读 Provider。
 *
 * 列（顺序即下标，模块按位置解析，不要插队）：
 * 0 enabled, 1 direct_mode, 2 direct_steps, 3 cadence_min, 4 cadence_max,
 * 5 quick_ramp, 6 ramp_per_min, 7 reset_token, 8 calib_display, 9 calib_token
 */
public class StepConfigProvider extends ContentProvider {
    public static final String PREFS = "step_sim";
    public static final String AUTHORITY = "com.laoba.multitool.stepconfig";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        Context context = getContext();
        SharedPreferences sp = context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        MatrixCursor cursor = new MatrixCursor(new String[]{
                "enabled", "direct_mode", "direct_steps", "cadence_min", "cadence_max",
                "quick_ramp", "ramp_per_min", "reset_token", "calib_display", "calib_token"});
        boolean enabled = sp != null && sp.getBoolean("enabled", false);
        boolean direct = sp == null || sp.getBoolean("direct_mode", true);
        int steps = sp == null ? 20000 : sp.getInt("direct_steps", 20000);
        int min = sp == null ? 165 : sp.getInt("cadence_min", 165);
        int max = sp == null ? 180 : sp.getInt("cadence_max", 180);
        boolean quick = sp == null || sp.getBoolean("quick_ramp", true);
        int ramp = sp == null ? 3000 : sp.getInt("ramp_per_min", 3000);
        int reset = sp == null ? 0 : sp.getInt("reset_token", 0);
        int calibDisplay = sp == null ? 0 : sp.getInt("calib_display", 0);
        int calibToken = sp == null ? 0 : sp.getInt("calib_token", 0);
        cursor.addRow(new Object[]{
                enabled ? 1 : 0, direct ? 1 : 0, steps, min, max, quick ? 1 : 0, ramp, reset, calibDisplay, calibToken});
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.item/step-config";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        // 模块进程（目标 App 的 UID）把自己当前的注入进度回传，供 UI 显示
        if (values == null) {
            return null;
        }
        Context ctx = getContext();
        String pkg = values.getAsString("pkg");
        Integer injected = values.getAsInteger("injected");
        if (ctx == null || pkg == null || injected == null) {
            return null;
        }
        Integer target = values.getAsInteger("target");
        String day = values.getAsString("day");
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("progress_" + pkg, (day == null ? "" : day) + "|" + injected
                        + "|" + (target == null ? 0 : target))
                .apply();
        return Uri.parse("content://" + AUTHORITY + "/progress/" + pkg);
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
