package com.laoba.multitool;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/** 给 LSPosed 模块进程读取步数模拟配置的只读 Provider */
public class StepConfigProvider extends ContentProvider {
    public static final String PREFS = "step_sim";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        Context context = getContext();
        SharedPreferences sp = context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        MatrixCursor cursor = new MatrixCursor(new String[]{"enabled", "cadence_min", "cadence_max"});
        boolean enabled = sp != null && sp.getBoolean("enabled", false);
        int min = sp == null ? 100 : sp.getInt("cadence_min", 100);
        int max = sp == null ? 180 : sp.getInt("cadence_max", 180);
        cursor.addRow(new Object[]{enabled ? 1 : 0, min, max});
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.item/step-config";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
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
