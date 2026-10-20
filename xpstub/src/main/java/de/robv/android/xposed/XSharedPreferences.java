package de.robv.android.xposed;

/** 编译期桩 */
public class XSharedPreferences {
    public XSharedPreferences(String packageName, String prefFileName) {
    }

    public XSharedPreferences(String packageName) {
    }

    public void reload() {
    }

    public boolean getBoolean(String key, boolean defValue) {
        return defValue;
    }

    public String getString(String key, String defValue) {
        return defValue;
    }

    public int getInt(String key, int defValue) {
        return defValue;
    }
}
