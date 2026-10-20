package de.robv.android.xposed;

/** 编译期桩 */
public final class XposedHelpers {
    public static Object newInstance(Class<?> clazz, Object... args) {
        return null;
    }

    public static Object getObjectField(Object obj, String name) {
        return null;
    }

    public static void setObjectField(Object obj, String name, Object value) {
    }

    public static void setIntField(Object obj, String name, int value) {
    }

    public static void setLongField(Object obj, String name, long value) {
    }

    public static void findAndHookMethod(Class<?> clazz, String methodName, Object... parameterTypesAndCallback) {
    }

    public static Class<?> findClass(String className, ClassLoader classLoader) {
        return null;
    }
}
