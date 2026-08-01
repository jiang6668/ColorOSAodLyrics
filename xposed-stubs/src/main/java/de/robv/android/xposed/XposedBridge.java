package de.robv.android.xposed;

import java.lang.reflect.Member;

public final class XposedBridge {
    private XposedBridge() {}
    public static void log(String text) {}
    public static void log(Throwable throwable) {}
    public static XC_MethodHook.Unhook hookMethod(Member method, XC_MethodHook callback) { return null; }
    public static Object invokeOriginalMethod(Member method, Object receiver, Object[] args)
            throws Throwable { return null; }
}
