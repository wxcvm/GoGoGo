package de.robv.android.xposed;

/** 编译期桩 */
public abstract class XC_MethodHook {
    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
    }

    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
    }

    public static class MethodHookParam {
        public Object[] args;
        public Object thisObject;
        public java.lang.reflect.Member method;

        public void setResult(Object result) {
        }

        public Object getResult() {
            return null;
        }

        public Throwable getThrowable() {
            return null;
        }
    }

    public static class Unhook {
    }
}
