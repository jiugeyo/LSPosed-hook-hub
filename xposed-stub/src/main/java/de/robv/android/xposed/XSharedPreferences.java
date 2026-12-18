package de.robv.android.xposed;

/**
 * 编译期 stub：LSPosed 支持 XSharedPreferences(String modulePackageName, String prefFileName)。
 */
public class XSharedPreferences {

    public XSharedPreferences(String modulePackageName, String prefFileName) {
    }

    public XSharedPreferences(String prefFileName) {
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

    public long getLong(String key, long defValue) {
        return defValue;
    }

    public boolean contains(String key) {
        return false;
    }

    public void reload() {
    }

    public boolean makeWorldReadable() {
        return true;
    }
}
