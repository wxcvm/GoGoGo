package com.laoba.multitool;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import androidx.preference.PreferenceManager;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;

import com.laoba.multitool.utils.GoUtils;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/**
 * NFC 工具：读取 NFC 标签中的 URL/包名并自动填入，或手动填写后模拟 NFC 跳转。
 */
public class NfcReaderActivity extends BaseActivity implements NfcAdapter.ReaderCallback {
    private static final String AAR_TYPE = "android.com:pkg";

    private NfcAdapter mNfcAdapter;
    private TextView mTvStatus;
    private TextView mTvSendStatus;
    private EditText mEtUrl;
    private EditText mEtPackage;
    private boolean mReaderEnabled = false;
    private boolean mWriteMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nfc_reader);

        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setTitle("NFC 工具");
        }

        mTvStatus = findViewById(R.id.tv_nfc_status);
        mTvSendStatus = findViewById(R.id.tv_nfc_send_status);
        mEtUrl = findViewById(R.id.et_nfc_url);
        mEtPackage = findViewById(R.id.et_nfc_package);

        // 恢复上次输入的 URL/包名
        android.content.SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(this);
        mEtUrl.setText(sp.getString("nfc_tool_url", ""));
        mEtPackage.setText(sp.getString("nfc_tool_pkg", ""));

        mEtPackage.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                updatePackageHint(s == null ? "" : s.toString().trim());
            }
        });

        findViewById(R.id.btn_nfc_copy_url).setOnClickListener(v -> copyText("跳转 URL", mEtUrl));
        findViewById(R.id.btn_nfc_copy_package).setOnClickListener(v -> copyText("应用包名", mEtPackage));
        findViewById(R.id.btn_nfc_simulate).setOnClickListener(v -> simulateNfc());
        findViewById(R.id.btn_nfc_write).setOnClickListener(v -> startWriteMode());
        findViewById(R.id.btn_nfc_settings).setOnClickListener(v -> {
            if (!GoUtils.openNfcSettings(this)) {
                GoUtils.DisplayToast(this, "无法打开 NFC 设置页");
            }
        });
        findViewById(R.id.btn_nfc_grant).setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("adb command", GoUtils.getNfcGrantCommand(this)));
                GoUtils.DisplayToast(this, "自动开启授权命令已复制");
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        mNfcAdapter = NfcAdapter.getDefaultAdapter(this);
        if (mNfcAdapter != null && !mNfcAdapter.isEnabled()) {
            int ret = GoUtils.enableNfcIfDisabled(this);
            if (ret == GoUtils.NFC_NEED_PERMISSION) {
                mTvStatus.setText("本机 NFC 未开启；自动开启需要 adb 授权，也可点下方「NFC 设置」手动开启。");
            }
        }
        refreshStatus();
        enableReaderIfPossible();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveInputs();
        if (mNfcAdapter != null && mReaderEnabled) {
            try {
                mNfcAdapter.disableReaderMode(this);
            } catch (Exception ignored) {
            }
            mReaderEnabled = false;
        }
    }

    private void refreshStatus() {
        if (mNfcAdapter == null) {
            mTvStatus.setText("本机不支持 NFC");
        } else if (mNfcAdapter.isEnabled()) {
            mTvStatus.setText("本机 NFC 已开启，碰标签即可自动填入。");
        } else {
            mTvStatus.setText("本机 NFC 未开启，请先开启 NFC（可点下方「NFC 设置」或授权后自动开启）。");
        }
    }

    private void enableReaderIfPossible() {
        if (mNfcAdapter == null || !mNfcAdapter.isEnabled()) {
            return;
        }
        try {
            Bundle options = new Bundle();
            options.putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250);
            mNfcAdapter.enableReaderMode(this, this,
                    NfcAdapter.FLAG_READER_NFC_A
                            | NfcAdapter.FLAG_READER_NFC_B
                            | NfcAdapter.FLAG_READER_NFC_F
                            | NfcAdapter.FLAG_READER_NFC_V,
                    options);
            mReaderEnabled = true;
        } catch (Exception e) {
            mTvStatus.setText("开启 NFC 读取失败：" + e.getMessage());
        }
    }

    private void updatePackageHint(String pkg) {
        TextView hint = findViewById(R.id.tv_nfc_pkg_hint);
        if (hint == null) {
            return;
        }
        if (pkg.isEmpty()) {
            hint.setText("");
            return;
        }
        PackageManager pm = getPackageManager();
        try {
            android.content.pm.ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
            hint.setTextColor(0xFF4CAF50);
            hint.setText("已安装：" + pm.getApplicationLabel(info));
        } catch (Exception e) {
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                hint.setTextColor(0xFF4CAF50);
                hint.setText("已安装该应用（未取到应用信息，仍可尝试模拟）");
            } else {
                hint.setTextColor(0xFFE53935);
                hint.setText("未检测到该包名的应用，模拟 NFC 会失败");
            }
        }
    }

    private void saveInputs() {
        PreferenceManager.getDefaultSharedPreferences(this).edit()
                .putString("nfc_tool_url", mEtUrl.getText().toString().trim())
                .putString("nfc_tool_pkg", mEtPackage.getText().toString().trim())
                .apply();
    }

    private void copyText(String label, EditText editText) {
        String value = editText.getText().toString().trim();
        if (value.isEmpty()) {
            GoUtils.DisplayToast(this, label + "为空");
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value));
            GoUtils.DisplayToast(this, label + "已复制");
        }
    }

    private void startWriteMode() {
        String url = mEtUrl.getText().toString().trim();
        String pkg = mEtPackage.getText().toString().trim();
        if (url.isEmpty() || pkg.isEmpty()) {
            showSendStatus("请先填写跳转 URL 和应用包名", false);
            return;
        }
        if (!url.contains("://")) {
            url = "https://" + url;
            mEtUrl.setText(url);
        }
        if (mNfcAdapter == null || !mNfcAdapter.isEnabled()) {
            showSendStatus("请先开启 NFC", false);
            refreshStatus();
            enableReaderIfPossible();
            return;
        }
        saveInputs();
        mWriteMode = true;
        mTvStatus.setText("写入模式：请把可写的 NFC 标签（NTAG213/215/216 等）靠近手机");
        showSendStatus("等待 NFC 标签…", true);
        enableReaderIfPossible();
    }

    private void writeTag(Tag tag) {
        String url = mEtUrl.getText().toString().trim();
        String pkg = mEtPackage.getText().toString().trim();
        try {
            Uri uri = Uri.parse(url);
            NdefMessage message = new NdefMessage(new NdefRecord[]{
                    NdefRecord.createUri(uri),
                    NdefRecord.createApplicationRecord(pkg)
            });
            Ndef ndef = Ndef.get(tag);
            if (ndef != null) {
                if (!ndef.isWritable()) {
                    showSendStatus("该 NFC 标签不可写（只读标签）", false);
                    mWriteMode = false;
                    return;
                }
                ndef.connect();
                ndef.writeNdefMessage(message);
                ndef.close();
                showSendStatus("写入成功：以后用手机碰这个标签就会触发跳转", true);
                mWriteMode = false;
                return;
            }
            android.nfc.tech.NdefFormatable formatable = android.nfc.tech.NdefFormatable.get(tag);
            if (formatable != null) {
                formatable.connect();
                formatable.format(message);
                formatable.close();
                showSendStatus("空白标签已格式化并写入成功", true);
                mWriteMode = false;
                return;
            }
            showSendStatus("该标签不支持 NDEF，无法写入", false);
            mWriteMode = false;
        } catch (Exception e) {
            mWriteMode = false;
            showSendStatus("写入失败：" + e.getMessage(), false);
        }
    }

    @Override
    public void onTagDiscovered(Tag tag) {
        if (mWriteMode) {
            writeTag(tag);
            return;
        }
        String url = null;
        String pkg = null;
        StringBuilder other = new StringBuilder();
        try {
            Ndef ndef = Ndef.get(tag);
            if (ndef != null) {
                ndef.connect();
                NdefMessage message = ndef.getNdefMessage();
                if (message != null) {
                    for (NdefRecord record : message.getRecords()) {
                        String[] parsed = parseRecord(record, other);
                        if (url == null && parsed[0] != null) {
                            url = parsed[0];
                        }
                        if (pkg == null && parsed[1] != null) {
                            pkg = parsed[1];
                        }
                    }
                }
                ndef.close();
            }
        } catch (Exception e) {
            other.append("读取标签失败: ").append(e.getMessage()).append(' ');
        }

        final String foundUrl = url;
        final String foundPkg = pkg;
        final String extra = other.toString().trim();
        runOnUiThread(() -> {
            boolean filled = false;
            if (foundUrl != null && !foundUrl.isEmpty()) {
                mEtUrl.setText(foundUrl);
                filled = true;
            }
            if (foundPkg != null && !foundPkg.isEmpty()) {
                mEtPackage.setText(foundPkg);
                updatePackageHint(foundPkg);
                filled = true;
            }
            if (filled) {
                mTvStatus.setText("已读取 NFC 标签，已自动填入链接/包名。");
            } else if (!extra.isEmpty()) {
                mTvStatus.setText("已读取标签，但未识别到 URL/包名（" + extra + "），可手动填写。");
            } else {
                mTvStatus.setText("已读取标签，但标签中没有 URL/包名，可手动填写。");
            }
            GoUtils.DisplayToast(NfcReaderActivity.this, "已读取 NFC 标签");
        });
    }

    /**
     * 解析单条 NDEF 记录。
     *
     * @return 长度为 2 的数组：[url, packageName]，未识别为 null
     */
    private String[] parseRecord(NdefRecord record, StringBuilder other) {
        String[] result = new String[]{null, null};
        try {
            short tnf = record.getTnf();
            byte[] type = record.getType();
            byte[] payload = record.getPayload();

            if (tnf == NdefRecord.TNF_EXTERNAL_TYPE
                    && Arrays.equals(type, AAR_TYPE.getBytes(StandardCharsets.UTF_8))) {
                result[1] = new String(payload, StandardCharsets.UTF_8).trim();
                return result;
            }

            if ((tnf == NdefRecord.TNF_WELL_KNOWN && Arrays.equals(type, NdefRecord.RTD_URI))
                    || tnf == NdefRecord.TNF_ABSOLUTE_URI) {
                Uri uri = record.toUri();
                if (uri != null) {
                    result[0] = uri.toString();
                }
                return result;
            }

            String text = null;
            if (tnf == NdefRecord.TNF_WELL_KNOWN && Arrays.equals(type, NdefRecord.RTD_TEXT)) {
                text = decodeTextRecord(payload);
            } else if (tnf == NdefRecord.TNF_MIME_MEDIA
                    && new String(type, StandardCharsets.UTF_8).toLowerCase(Locale.US).startsWith("text/plain")) {
                text = new String(payload, StandardCharsets.UTF_8).trim();
            }

            if (text != null) {
                String[] parts = text.split("\\s+");
                for (String part : parts) {
                    String candidate = part.trim();
                    if (candidate.isEmpty()) {
                        continue;
                    }
                    if (result[0] == null && looksLikeUrl(candidate)) {
                        result[0] = candidate;
                    } else if (result[1] == null && looksLikePackage(candidate)) {
                        result[1] = candidate;
                    }
                }
                if (result[0] == null && result[1] == null) {
                    other.append(text.length() > 40 ? text.substring(0, 40) : text).append(' ');
                }
                return result;
            }

            other.append("记录(").append(hex(payload)).append(") ");
        } catch (Exception e) {
            other.append("解析失败 ");
        }
        return result;
    }

    private String decodeTextRecord(byte[] payload) {
        if (payload.length < 1) {
            return null;
        }
        int status = payload[0] & 0xFF;
        int languageLength = status & 0x3F;
        java.nio.charset.Charset charset = (status & 0x80) == 0
                ? StandardCharsets.UTF_8 : StandardCharsets.UTF_16;
        int start = 1 + languageLength;
        if (start > payload.length) {
            return null;
        }
        return new String(payload, start, payload.length - start, charset).trim();
    }

    private boolean looksLikeUrl(String text) {
        String lower = text.toLowerCase(Locale.US);
        return lower.startsWith("http://") || lower.startsWith("https://")
                || lower.startsWith("alipays://") || lower.startsWith("weixin://")
                || lower.contains("://");
    }

    private boolean looksLikePackage(String text) {
        if (text.contains(" ") || text.contains("/") || text.contains(":") || text.length() < 3) {
            return false;
        }
        return text.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+");
    }

    private String hex(byte[] bytes) {
        if (bytes == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format(Locale.US, "%02X", b & 0xFF));
        }
        return sb.toString();
    }

    private void simulateNfc() {
        String url = mEtUrl.getText().toString().trim();
        String pkg = mEtPackage.getText().toString().trim();
        if (url.isEmpty() || pkg.isEmpty()) {
            showSendStatus("请先填写跳转 URL 和应用包名", false);
            return;
        }
        if (!url.contains("://")) {
            url = "https://" + url;
            mEtUrl.setText(url);
        }
        saveInputs();
        PackageManager pm = getPackageManager();
        final Uri uri = Uri.parse(url);

        // 方案 1：模拟真实的 NFC 标签事件（ACTION_NDEF_DISCOVERED），大多数支持 NFC 标签的 App 走这条
        try {
            NdefRecord record = NdefRecord.createUri(uri);
            NdefMessage message = new NdefMessage(new NdefRecord[]{record});
            Intent ndefIntent = new Intent(NfcAdapter.ACTION_NDEF_DISCOVERED);
            ndefIntent.setData(uri);
            ndefIntent.putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, new NdefMessage[]{message});
            ndefIntent.addCategory(Intent.CATEGORY_DEFAULT);
            ndefIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ndefIntent.setPackage(pkg);
            startActivity(ndefIntent);
            showSendStatus("已发送模拟 NFC 标签事件", true);
            return;
        } catch (ActivityNotFoundException ignored) {
        } catch (Exception ignored) {
        }

        // 方案 2：普通深链 ACTION_VIEW 并定向到目标应用
        try {
            Intent viewIntent = new Intent(Intent.ACTION_VIEW, uri);
            viewIntent.addCategory(Intent.CATEGORY_DEFAULT);
            viewIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            viewIntent.setPackage(pkg);
            startActivity(viewIntent);
            showSendStatus("已通过深链跳转", true);
            return;
        } catch (ActivityNotFoundException ignored) {
        } catch (Exception ignored) {
        }

        // 方案 3：只打开应用首页
        Intent launch = pm.getLaunchIntentForPackage(pkg);
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(launch);
                showSendStatus("目标应用无法解析该链接，已只打开应用", true);
                return;
            } catch (Exception ignored) {
            }
        }

        showSendStatus("模拟失败：NDEF 标签事件和深链都未被 " + pkg
                + " 接收（可能该校验 NFC 来源），可改用下方「写入 NFC 标签」用实体标签触发", false);
    }

    private void showSendStatus(String message, boolean success) {
        mTvSendStatus.setVisibility(View.VISIBLE);
        mTvSendStatus.setText(message);
        mTvSendStatus.setTextColor(success ? 0xFF4CAF50 : 0xFFE53935);
        GoUtils.DisplayToast(this, message);
    }
}
