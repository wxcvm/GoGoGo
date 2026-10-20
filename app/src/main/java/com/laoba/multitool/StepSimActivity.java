package com.laoba.multitool;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;

import androidx.appcompat.app.ActionBar;

import com.laoba.multitool.utils.GoUtils;

/** 步数模拟配置（需在 LSPosed 中启用本应用并勾选目标应用） */
public class StepSimActivity extends BaseActivity {
    private CheckBox mCbEnabled;
    private EditText mEtMin;
    private EditText mEtMax;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_step_sim);

        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setTitle("步数模拟（LSPosed）");
        }

        mCbEnabled = findViewById(R.id.cb_step_enabled);
        mEtMin = findViewById(R.id.et_step_min);
        mEtMax = findViewById(R.id.et_step_max);
        Button save = findViewById(R.id.btn_step_save);

        SharedPreferences sp = getSharedPreferences(StepConfigProvider.PREFS, Context.MODE_PRIVATE);
        mCbEnabled.setChecked(sp.getBoolean("enabled", false));
        mEtMin.setText(String.valueOf(sp.getInt("cadence_min", 100)));
        mEtMax.setText(String.valueOf(sp.getInt("cadence_max", 180)));

        save.setOnClickListener(v -> saveConfig());
    }

    private void saveConfig() {
        int min;
        int max;
        try {
            min = Integer.parseInt(mEtMin.getText().toString().trim());
            max = Integer.parseInt(mEtMax.getText().toString().trim());
        } catch (Exception e) {
            GoUtils.DisplayToast(this, "请输入数字");
            return;
        }
        if (min < 40 || min > 240 || max < min + 10 || max > 260) {
            GoUtils.DisplayToast(this, "步频范围需满足：40 ≤ 最小 ≤ 240，最大 ≥ 最小+10，且 ≤ 260");
            return;
        }
        getSharedPreferences(StepConfigProvider.PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("enabled", mCbEnabled.isChecked())
                .putInt("cadence_min", min)
                .putInt("cadence_max", max)
                .apply();
        GoUtils.DisplayToast(this, "已保存。请在 LSPosed → 模块 → 本应用 中启用，并在作用域里勾选支付宝等目标应用，然后重启目标应用。");
    }
}
