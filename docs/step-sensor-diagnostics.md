# 计步硬件诊断与测试记录

## 范围
本诊断仅检查本应用测试进程通过 Android 公共 SensorManager API 可见的硬件能力，不生成或修改步数，不访问其他应用，也不注册传感器监听器。

## 执行
在已配置 Android SDK、Gradle 依赖及授权测试设备的开发环境中执行：

```sh
./gradlew :app:connectedNormalDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.laoba.multitool.StepSensorCapabilityTest
```

Windows 使用 gradlew.bat。通过 Android Studio Logcat 查看标签 StepSensorCapability。

## 结果判读
- available：系统向测试进程提供对应传感器；不代表已经获得运动数据或第三方应用同步成功。
- unavailable：系统未提供对应传感器；由于属于可选硬件，不单独判为测试失败。
- Sensor service unavailable：系统传感器服务不可用，测试失败。

## 建议记录
记录设备型号、Android API 级别、应用构建变体、测试通过/失败结果以及两类传感器的可用性。不要收集账号、设备唯一标识或实际运动历史。

## 尚未验证
本次新增测试尚未完成 Gradle 构建、设备安装或真实设备执行；Android 17 兼容性不应仅凭源码检查认定。现有工程 compileSdk 与 targetSdk 均为 32，升级 SDK 前应单独核查依赖和构建兼容性。
