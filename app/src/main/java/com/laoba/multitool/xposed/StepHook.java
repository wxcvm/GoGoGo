package com.laoba.multitool.xposed;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * LSPosed 模块入口：LSPosed 作用域里勾选了哪些应用，就在哪些应用进程里安装计步 Hook。
 * 是否启用、步频范围通过本 App 的 ContentProvider 读取（见 StepEmitter.Config）。
 */
public class StepHook implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        try {
            if (lpparam == null || lpparam.packageName == null) {
                return;
            }
            if ("com.laoba.multitool".equals(lpparam.packageName)) {
                return;
            }
            XposedBridge.log("[StepSim] loaded in " + lpparam.packageName);
            StepEmitter.install();
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
    }
}
