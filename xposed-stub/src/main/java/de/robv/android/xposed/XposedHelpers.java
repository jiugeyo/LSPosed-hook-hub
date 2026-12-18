package de.robv.android.xposed;

/**
 * 编译期 stub：与 LSPosed 2.2.2 传统 API 兼容层签名保持一致。
 * 注意 findAndHookMethod 的返回类型是 XC_MethodHook.Unhook（不是旧版 Set）。
 */
public final class XposedHelpers {

    public static XC_MethodHook.Unhook findAndHookMethod(String className, ClassLoader classLoader,
            String methodName, Object... parameterTypesAndCallback) {
        return null;
    }

    public static XC_MethodHook.Unhook findAndHookMethod(Class<?> clazz, String methodName,
            Object... parameterTypesAndCallback) {
        return null;
    }

    public static Object callMethod(Object obj, String methodName, Object... args) {
        return null;
    }

    public static Class<?> findClass(String className, ClassLoader classLoader) {
        return null;
    }
}
