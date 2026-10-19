package com.zcshou.gogogo;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;

import com.zcshou.utils.GoUtils;

import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.Locale;

/**
 * NFC 标签读取：读取 UID / 技术类型 / NDEF 文本或 URI。
 */
public class NfcReaderActivity extends BaseActivity implements NfcAdapter.ReaderCallback {
    private NfcAdapter mNfcAdapter;
    private TextView mTvStatus;
    private TextView mTvResult;
    private boolean mReaderEnabled = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nfc_reader);

        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setTitle("NFC 标签读取");
        }

        mTvStatus = findViewById(R.id.tv_nfc_status);
        mTvResult = findViewById(R.id.tv_nfc_result);

        Button btnTry = findViewById(R.id.btn_nfc_try);
        Button btnSettings = findViewById(R.id.btn_nfc_settings);
        Button btnCopy = findViewById(R.id.btn_nfc_copy);

        btnTry.setOnClickListener(v -> {
            int ret = GoUtils.enableNfcIfDisabled(this);
            if (ret == GoUtils.NFC_ENABLED) {
                GoUtils.DisplayToast(this, "NFC 已开启");
            } else if (ret == GoUtils.NFC_NEED_PERMISSION) {
                GoUtils.DisplayToast(this, "自动开启需要 adb 授权，可点“复制自动开启授权命令”");
            } else if (ret == GoUtils.NFC_ALREADY_ON) {
                GoUtils.DisplayToast(this, "NFC 已经是开启状态");
            } else {
                GoUtils.DisplayToast(this, "开启失败，请到系统设置中手动开启");
            }
            refreshStatus();
            enableReaderIfPossible();
        });
        btnSettings.setOnClickListener(v -> {
            if (!GoUtils.openNfcSettings(this)) {
                GoUtils.DisplayToast(this, "无法打开 NFC 设置页");
            }
        });
        btnCopy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("adb command", GoUtils.getNfcGrantCommand(this)));
                GoUtils.DisplayToast(this, "命令已复制到剪贴板");
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        mNfcAdapter = NfcAdapter.getDefaultAdapter(this);
        refreshStatus();
        enableReaderIfPossible();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mNfcAdapter != null && mReaderEnabled) {
            try {
                mNfcAdapter.disableReaderMode(this);
            } catch (Exception ignored) {
            }
            mReaderEnabled = false;
        }
    }

    private void refreshStatus() {
        if (mTvStatus == null) {
            return;
        }
        if (mNfcAdapter == null) {
            mTvStatus.setText("本机不支持 NFC");
            return;
        }
        if (mNfcAdapter.isEnabled()) {
            mTvStatus.setText("NFC 已开启，把标签靠近手机背面即可读取");
        } else {
            mTvStatus.setText("NFC 未开启：可点“尝试开启 NFC”，或到系统设置中开启");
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
            mTvResult.setText("开启 NFC 读取失败：" + e.getMessage());
        }
    }

    @Override
    public void onTagDiscovered(Tag tag) {
        StringBuilder sb = new StringBuilder();
        sb.append("UID: ").append(bytesToHex(tag.getId())).append('\n');
        sb.append("技术: ").append(Arrays.toString(tag.getTechList())).append('\n');
        try {
            Ndef ndef = Ndef.get(tag);
            if (ndef != null) {
                ndef.connect();
                NdefMessage message = ndef.getNdefMessage();
                if (message != null && message.getRecords().length > 0) {
                    for (NdefRecord record : message.getRecords()) {
                        sb.append("记录: ").append(describeRecord(record)).append('\n');
                    }
                } else {
                    sb.append("NDEF: 无数据\n");
                }
                ndef.close();
            } else {
                sb.append("NDEF: 非 NDEF 标签\n");
            }
        } catch (Exception e) {
            sb.append("读取 NDEF 失败: ").append(e.getMessage()).append('\n');
        }
        final String text = sb.toString();
        runOnUiThread(() -> {
            mTvResult.setText(text);
            GoUtils.DisplayToast(NfcReaderActivity.this, "已读取到 NFC 标签");
        });
    }

    private String describeRecord(NdefRecord record) {
        try {
            if (record.getTnf() == NdefRecord.TNF_WELL_KNOWN
                    && Arrays.equals(record.getType(), NdefRecord.RTD_TEXT)) {
                byte[] payload = record.getPayload();
                if (payload.length > 1) {
                    int status = payload[0] & 0xFF;
                    int languageLength = status & 0x3F;
                    Charset charset = (status & 0x80) == 0 ? Charset.forName("UTF-8") : Charset.forName("UTF-16");
                    int textStart = 1 + languageLength;
                    return "文本: " + new String(payload, textStart, payload.length - textStart, charset);
                }
            }
            if (record.getTnf() == NdefRecord.TNF_WELL_KNOWN
                    && Arrays.equals(record.getType(), NdefRecord.RTD_URI)) {
                return "URI: " + record.toUri();
            }
            if (record.getTnf() == NdefRecord.TNF_MIME_MEDIA) {
                return "MIME(" + new String(record.getType(), Charset.forName("UTF-8")) + "): "
                        + new String(record.getPayload(), Charset.forName("UTF-8"));
            }
            return "数据: " + bytesToHex(record.getPayload());
        } catch (Exception e) {
            return "解析失败: " + e.getMessage();
        }
    }

    private String bytesToHex(byte[] bytes) {
        if (bytes == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format(Locale.US, "%02X", b & 0xFF));
        }
        return sb.toString();
    }
}
