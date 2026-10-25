<p align="center">
<img src="./docs/images/LOGO.png" height="80"/>
</p>

<div align="center">

[![GitHub stars](https://img.shields.io/github/stars/ZCShou/GoGoGo?logo=github)](https://github.com/ZCShou/GoGoGo/stargazers)
[![GitHub forks](https://img.shields.io/github/forks/ZCShou/GoGoGo?logo=github)](https://github.com/ZCShou/GoGoGo/network)
[![license](https://img.shields.io/github/license/ZCShou/GoGoGo)](https://github.com/ZCShou/GoGoGo/blob/master/LICENSE)
[![GitHub Release](https://img.shields.io/github/v/release/ZCShou/GoGoGo?label=Release)](https://github.com/ZCShou/GoGoGo/releases)
[![standard-readme compliant](https://img.shields.io/badge/readme%20style-standard-brightgreen.svg?style=flat-square)](https://github.com/RichardLitt/standard-readme)
</div>
<div align="center">

[![Build Check](https://github.com/ZCShou/GoGoGo/actions/workflows/build-check.yml/badge.svg)](https://github.com/ZCShou/GoGoGo/actions/workflows/build-check.yml)
[![CodeQL](https://github.com/ZCShou/GoGoGo/actions/workflows/codeql-analysis.yml/badge.svg)](https://github.com/ZCShou/GoGoGo/actions/workflows/codeql-analysis.yml)
</div>


# GoGoGo (二次开发版)
> **声明：**
> 本项目是基于原作者 [ZCShou/GoGoGo](https://github.com/ZCShou/GoGoGo) 进行的二次开发修改版本。
> 感谢原作者的开源精神！
>
> 遵循 GPL-3.0 开源协议，本项目已开源全量代码。
> 
> **二次开发作者：** [DuckXiu](https://github.com/DuckXiu)
> **二次开发项目地址：** https://github.com/DuckXiu/GoGoGo
## 本版本主要修改内容：
1. 增加路线模拟功能 使其成为一个路线模拟的软件。



<div align="center">
影梭 - 用于 Android 8.0+ 的无需 ROOT 权限的虚拟定位 APP
</div>

## 简介
&emsp;&emsp;影梭是一个基于 Android 调试 API + 百度地图及定位 SDK 实现的安卓定位修改工具，并且同时实现了一个可以自由控制移动的摇杆。使用影梭，不需要 ROOT 权限就可以随意修改自己的当前位置以及模拟移动。

1. 源码仓库：[Github](https://github.com/ZCShou/GoGoGo)（推荐）、[Gitee](https://gitee.com/itexp/gogogo)（镜像）
2. 下载地址：[Github](https://github.com/ZCShou/GoGoGo/releases)（推荐）、[Gitee](https://gitee.com/itexp/gogogo/releases)（镜像）

## 警告一
&emsp;&emsp;**最近，有网友直接白嫖影梭后改名为标枪定位，然后添加广告（除了加广告，功能没有任何改变），但是，没有按照 GPLv3 协议的要求进行开源（我已经联系过该网友进了提醒，但并没有收到回复），在此提醒：**
1. **开源 ≠ 白嫖，请遵循开源协议**
2. **GPL 的法律效力在国内相关诉讼案例很多，请自行搜索，权衡利弊。影梭保留追究相关侵权人员法律责任的所有权利！**
3. **开源不易，且行且珍惜**

## 警告二
&emsp;&emsp;**最近，有很多人将影梭用在校园运动类 APP（包括但不限于闪动校园、TakeTwo、运动世界校园等）中作弊，开发者也收到了很多人提问为何影梭定位并不起作用或者寻求对影梭的改进，在此提醒：**
1. **影梭不支持任何校园运动类 APP 的作弊行为**
2. **影梭开发者也不赞同采用任何形式在校园运动中作弊**

## 背景
&emsp;&emsp;之前在玩一款 VR 游戏：一起来捉妖。为了省事，就想有没有可以更改位置的 APP。经过一番摸索发现确实有不少可以修改位置的 APP。但是，绝大多数这种 APP 都是收费的，而且贼贵！

&emsp;&emsp;我比较感兴趣的是这样的技术是如何实现的，因此，决定研究研究自己写一个！现在游戏已经弃坑了，但是技术不能丢。因此，将研究结果开源出来方便大家一起学习！但是请注意（重要的事情说三遍！否则后果自负）：

1. 该 APP 仅仅是为了学习 Android + 百度地图的实现方法，请勿用于游戏作弊！
2. 该 APP 仅仅是为了学习 Android + 百度地图的实现方法，请勿用于游戏作弊！
3. 该 APP 仅仅是为了学习 Android + 百度地图的实现方法，请勿用于游戏作弊！

## 功能
1. 定位修改
2. 摇杆控制移动
3. 历史记录
4. 位置搜索
5. 直接输入坐标

## 截图
![joystick.jpg](./docs/images/joystick.jpg)
![search_history.jpg](./docs/images/search_history.jpg)
![map.jpg](./docs/images/map.jpg)

## 用法
1. 下载 APK 直接安装
2. 启动影梭，赋予相关权限
3. 单击地图位置，然后点击启动按钮

## 文档
&emsp;&emsp;由于本人并不是做移动开发的，很多功能代码写的都比较差。我也第一次写  Android APP，目前还处在学习中。。。此外，就一个简单的 APP，应该也不需要啥文档，开发过程中遇到的一些问题，我一般都会记录在个人博客中，具体参见：https://blog.csdn.net/zcshoucsdn/category_10559121.html

&emsp;&emsp;如果有疑问可以直接搜索 ISSUE 或者 在上面直接提交问题。

## 参考
&emsp;&emsp;由于本人也是个新手，纯属业余瞎搞，因此，在写影梭的过程中，参考了很多网友分享的技术文章、示例代码等。包括但不限于以下列出的几个：
1. https://github.com/Hilaver/MockGPS
2. https://github.com/bxxfighting/together-go
3. https://github.com/P72B/Mocklation

&emsp;&emsp;还有些 CSDN 上的文章，目前不记得地址了，如果您发现其中有直接引用或借鉴您的地方，请与我联系，我会再第一时间进行处理，谢谢！

## FAQ
Q：为何不支持 Android 8.0 以下版本？

A：因为手里没有机器无法进行适配。。。

Q：为何定位不是很稳定，偶尔会飘回真实位置？

A：这是是由于实现原理导致的，Android 调试 API 固有的问题。确切的说，应该是由于手机本身还开启了其他定位方式（例如，基站定位、wifi定位等）导致的

Q：是否支持鸿蒙系统？

A：经过测试，影梭可以在鸿蒙系统上正常运行。

Q：为何在微信等腾讯系应用上定位不起作用？

A：建议去问一下腾讯。

Q：编译时 java 报错？

A：Gradle 使用的 java 版本与 Android Studio 使用的不一致。Gradle 默认会在环境变量中搜索 JAVA_HOME 来确定 Java 位置。

## 如何贡献
1. FORK -> PR
2. 加入影梭开发，共同完善

## 许可证
GPL-3.0-only © ZCShou

[![FOSSA Status](https://app.fossa.com/api/projects/git%2Bgithub.com%2FZCShou%2FGoGoGo.svg?type=large&issueType=license)](https://app.fossa.com/projects/git%2Bgithub.com%2FZCShou%2FGoGoGo?ref=badge_large&issueType=license)


## 本分支（wxcvm 优化版）改动

1. **去掉每次启动的开屏页**：直接进入地图主界面；首次启动仅弹一次《用户协议与隐私政策》。
2. **启动自动开启 NFC**：需要一次性授权（普通应用无法静默修改 NFC 状态）：
   ```
   adb shell pm grant com.zcshou.gogogo android.permission.WRITE_SECURE_SETTINGS
   ```
   未授权时会弹窗提示，也可跳转系统 NFC 设置手动开启。
3. **路线模拟支持步频控制**：可按"步频（步/分）+ 步幅（米）"驱动移动，速度 = 步频 / 60 × 步幅；实时显示步数、距离、平均步频、速度。
4. **同步上游 master 改进**：恢复完整设置页（移动速度/海拔/随机偏移/日志/历史过期）、恢复位置搜索、恢复历史记录入口、恢复搜索框清除按钮、首次启动用户协议与隐私政策。
5. **修复**：手动输入 GPS 坐标经纬度参数写反、服务未连接时传送的空指针、模拟页 MapView 生命周期、模拟结束状态与按钮不同步。
6. **工程**：移除未使用的 secrets-gradle-plugin / ndkVersion，修正 keystore 路径为跨平台写法，BuildConfig 使用真实百度 AK，便于 CI 构建。

> 说明：上游 2.1.0（VirtGO）仅发布二进制、公开 master 源码仍停留在 1.12.3，因此无法直接同步 2.1.0 的源码功能（圆形摇杆/Fused Provider/WGS-84 统一等）。

## 使用 GitHub Actions 构建 APK

仓库已提供 `.github/workflows/build-apk.yml`，推送代码或手动触发即可：

- 自动构建：推送到任意分支后在 Actions 页查看运行，或在 Actions → Build APK → Run workflow 手动触发；
- 产物：运行结束后在该次 run 的 **Artifacts** 中下载 `gogogo-apk-<run_number>.zip`（内含 debug 与 release APK，release 使用仓库内 keystore 签名）；
- 打 tag 推送时会自动创建 GitHub Release 并附上 APK；
- 首次使用 fork 时若 Actions 被禁用，请在仓库 Settings → Actions → General 中允许运行。


## 重要：百度地图 AK（地图/定位/搜索依赖）

仓库内原有的百度 AK 已被百度禁用（实测 reverse_geocoding 返回 `status=240 APP 服务被禁用`），
用它构建的 APK 会出现**地图空白、定位不可用、搜索/逆地理编码失败**。必须换成自己的 AK：

1. 打开 https://lbsyun.baidu.com/ ，创建应用：
   - 应用类型：Android SDK
   - 包名：`com.zcshou.gogogo`
   - 签名 SHA1：`322fe6056c2f116dcdedacff23025a2968fd45d2`（来自 `keystore/GoGoGo.jks`）
2. 两种配置方式（选一种）：
   - 本地构建：在项目根目录 `local.properties` 中加
     ```
     MAPS_API_KEY=你的AK
     MAPS_SAFE_CODE=
     ```
   - GitHub Actions：仓库 Settings → Secrets and variables → Actions，新增 Secret `MAPS_API_KEY`（可选 `MAPS_SAFE_CODE`），workflow 会自动写入 `local.properties`。
3. 重新构建后打开 App → 左侧菜单 → **运行诊断**，可看到"百度 AK：有效/无效（status=...）"。

## NFC 自动开启

- 启动时会尝试自动开启 NFC；未授予 `WRITE_SECURE_SETTINGS` 时弹窗提示。
- 左侧菜单新增 **NFC 自动开启**：显示 NFC 状态/授权状态，可尝试开启、跳转 NFC 设置、复制授权命令：
  ```
  adb shell pm grant com.zcshou.gogogo android.permission.WRITE_SECURE_SETTINGS
  ```

## 运行诊断

左侧菜单 → **运行诊断**，可检查：定位权限、GPS、网络、开发者选项、NFC 状态/授权、百度 AK 是否有效。


## 1.12.6 更新

- **移除主界面“点我进行初始化”遮挡文字**（原来是一层提示，会挡住启动按钮/地图操作）。
- **修复“定位跑到别的省”**：不再把济南默认坐标当作模拟位置注入；服务重启/裸启动不再重置坐标；自动恢复上次使用的位置；选点会被记住。
- **模拟定位稳定性**：每 5 秒兜底重建 GPS/Network 测试 Provider，增加 Fused Provider（部分 ROM 不支持会自动跳过）；注入失败时会弹一次提示，而不是静默失效。
- **NFC**：左侧菜单新增「NFC 自动开启」「NFC 标签读取」「权限与设置」；NFC 读取支持 UID、技术列表、NDEF 文本/URI；未开启时会提示并可跳转 NFC 设置。
- **权限与设置**：集中查看定位权限/开发者选项/NFC 状态，并可一键跳转应用设置、开发者选项、NFC 设置；拒绝定位权限时弹“去设置”。
- **健身运动**：路线模拟页新增步行/慢跑/快跑预设（步频+步幅），实时显示步数、距离、时长、配速、卡路里、步频，结束后弹出运动数据汇总。


## 1.12.7 更新：NFC 工具（读取 + 模拟跳转）

左侧菜单 → 「NFC 工具」，对应原来的读取/模拟页面：

- **读取**：碰 NFC 标签自动解析 UID/NDEF，自动填入**跳转 URL** 与**应用包名**（支持 URI 记录、Android Application Record `android.com:pkg`、TEXT 记录、text/plain MIME 记录）。
- **编辑**：URL、包名可手动修改；「复制链接」「复制包名」一键复制；包名输入后实时显示**是否已安装**及应用名称。
- **模拟 NFC**：按填写的 URL + 包名构造 `ACTION_VIEW` 深链 Intent 并定向到目标包；若应用未声明该链接，则回退为直接打开该应用；状态区显示「已发送模拟跳转」。
- **NFC 状态**：未开启时提示，可自动尝试开启、跳转 NFC 设置、复制 adb 授权命令。


## 1.12.8 更新

- **NFC 已开启仍弹授权窗**：启动时先判断 NFC 是否已开，已开直接不处理；授权引导只在 NFC 未开且缺少授权时出现；弹窗新增「不再提示」（可在左侧菜单「NFC 自动开启」重新查看）。
- **开发者选项已选中仍提示未授权**：模拟位置判定改为 AppOps `android:mock_location` 直接查询系统授权，不再依赖 addTestProvider 探测（避免残留 Provider 导致误判）。
- **运行诊断增强**：新增「模拟位置授权」状态；新增「模拟定位自检」按钮，会真正注入一次测试位置并给出成功/失败结果。
- **配速可调**：路线模拟新增「按配速」模式（分钟/公里，如 5.30 = 5'30"/km），自动换算速度与步频，与速度/步频模式互斥。


## 1.12.9 更新：包名/应用名伪装 + 权限精简 + 后台注入修复

> 背景：部分 App（校跑/银行/游戏反作弊等）会扫描已安装应用，遇到已知包名（如 com.zcshou.gogogo）、ACCESS_MOCK_LOCATION 权限或正在运行的模拟位置 Provider 时会弹“检测到模拟定位软件”。参考“老八 多功能版”APK 的做法（其包名为 com.anthropic.claude、应用名“老八 多功能版”），本版做了以下调整：

- **包名改为 `com.laoba.multitool`**（可通过 `local.properties` 的 `APP_ID=` 或 `-PAPP_ID=` 自定义）；应用名改为“老八 多功能版”。
- **精简权限**：移除 ACCESS_MOCK_LOCATION、READ_PHONE_STATE、READ_EXTERNAL_STORAGE、SYSTEM_ALERT_WINDOW、WRITE_SETTINGS、READ_LOGS、MOUNT_UNMOUNT_FILESYSTEMS、REQUEST_INSTALL_PACKAGES、ACCESS_BACKGROUND_LOCATION、CHANGE_WIFI_STATE、VIBRATE、WAKE_LOCK 等；仅保留定位/网络/前台服务/NFC/WRITE_SECURE_SETTINGS。
- **后台模拟定位修复**：路线模拟页只绑定服务，开始模拟后才标记为 started；未模拟时退出页面会停止服务；服务在“未开始传送/模拟”前不注入模拟位置，避免后台一直挂着模拟 Provider 被其他 App 检测到。
- 说明：应用包名变了，与旧版（com.zcshou.gogogo）可以共存；**请卸载旧版**，否则旧包仍会被扫描到。
- 说明：改名/减权限只能降低“被扫描到”的概率，不能保证所有第三方 App 都不检测；另外自动开 NFC 所需的 WRITE_SECURE_SETTINGS 权限本身也可能被部分安全类 App 关注。


## 1.12.10 更新：类名/包名彻底伪装

- 应用包名：`com.laoba.multitool`（可通过 `local.properties` 的 `APP_ID=` 或 `-PAPP_ID=` 修改）
- 应用名：老八 多功能版
- **所有 Java 包名/类名由 `com.zcshou.*` 改为 `com.laoba.multitool.*`**（Activity/Service/自定义 View 全部更名，APK 的 dex/manifest 里不再有 com.zcshou 字样），与“老八 多功能版”参考 APK 的做法一致。
- 权限只保留：定位、WiFi/网络状态、前台服务、INTERNET、NFC、WRITE_SECURE_SETTINGS。
- 后台模拟注入已限制：未开始传送/模拟前不注入模拟位置，退出路线页会停止服务。

### 安装注意
- 新包与旧版（com.zcshou.gogogo）是不同应用，**先卸载旧版**，否则旧包仍可能被其他 App 扫描到并弹提示。
- NFC 自动开启授权命令（新包名）：
  ```
  adb shell pm grant com.laoba.multitool android.permission.WRITE_SECURE_SETTINGS
  ```
- 如果要继续用百度地图：需要在 lbsyun.baidu.com 按 **新包名 com.laoba.multitool** + 签名 SHA1 `322fe6056c2f116dcdedacff23025a2968fd45d2` 重新申请 AK，或通过 `local.properties` 的 `APP_ID` 改回你已注册的包名。


## 1.12.11 更新：恢复模拟位置应用列表显示

- 恢复声明 `android.permission.ACCESS_MOCK_LOCATION`：Android 的“开发者选项 → 选择模拟位置信息应用”列表是按该权限筛选应用的，1.12.9/1.12.10 移除后导致列表里找不到本应用。
- 保留 1.12.10 的包名/类名伪装与权限精简（其他高危权限仍已移除）。
- 权衡：该权限声明本身可能被部分“反作弊/安全”App 当作模拟定位软件特征；如果更在意不被弹提示、且有 adb 条件，可以不装带该权限的版本，改用：
  `adb shell appops set com.laoba.multitool android:mock_location allow`


## 1.12.12 更新：normal / adb 双版本（推荐用 ADB 授权）

为了兼顾“能在开发者选项里选中”和“少被其他 App 扫描”，从本版开始产出两个 APK（同包名，任选其一安装）：

| 版本 | 权限声明 | 模拟位置授权方式 | NFC 自动开启 |
|---|---|---|---|
| **normal** | 声明 ACCESS_MOCK_LOCATION、WRITE_SECURE_SETTINGS | 开发者选项里选“老八 多功能版”，或 adb appops | 可用 adb pm grant 授权后自动开 |
| **adb** | 不声明这两个权限 | 必须用 adb appops 授权 | 不可自动开；可用 adb svc 或手动开 |

### ADB 版授权命令
```
# 模拟位置（必需，执行一次即可，重启/卸载后需重做）
adb shell appops set com.laoba.multitool android:mock_location allow

# 撤销
adb shell appops set com.laoba.multitool android:mock_location deny

# NFC 开关（可选，部分机型支持 svc nfc；不支持就手动开）
adb shell svc nfc enable
```

### 验证
- App 内左侧菜单 → **ADB 授权助手**：显示当前包名，一键复制上面两条命令；
- **运行诊断 → 模拟定位自检**：显示 ✅ 表示模拟位置真正可用；
- NFC 工具/自动开启页可查看 NFC 状态。

> 注意：normal 与 adb 两个 APK 的包名相同，不能同时安装；切换版本会覆盖安装（数据保留）。


## 1.12.13 更新：NFC 工具“未安装该包名应用”修复

- 原因：Android 11+ 的**包可见性限制**。本应用 targetSdk 32，查询未在 `<queries>` 中声明的第三方包（如 `com.eg.android.AlipayGphone`）会返回 NameNotFound，页面误报“未安装”。
- 修复：
  1. 声明 `QUERY_ALL_PACKAGES`（normal/adb 两版都加，与“老八 多功能版”参考 APK 做法一致）；
  2. “模拟 NFC”不再先查安装状态再拦截，而是直接尝试 `ACTION_VIEW` 启动，失败才回退“打开应用/未安装”提示；
  3. 包名提示增加 launchIntent 兜底，识别更准。
- 注意：应用分身/工作资料里的应用受系统隔离，仍可能检测不到。


## 1.12.14 更新：NFC 工具模拟跳转 + 输入记忆

- **模拟 NFC 改为优先发送 NFC 标签事件**：构造 `ACTION_NDEF_DISCOVERED` + `EXTRA_NDEF_MESSAGES`（URI 记录）并定向目标包；失败再尝试普通深链 `ACTION_VIEW`，最后回退打开应用首页。状态栏会显示实际使用的方式。
- **输入记忆**：跳转 URL、应用包名自动保存，退出页面/重进自动恢复。
- 说明：普通 App 发出的 NDEF Intent 与系统 NfcService 派发的真实标签事件在来源上不同，部分 App（如支付类）会校验来源并拒绝，此时只能通过真实 NFC 标签触发（后续可加“写 NFC 标签”功能）。


## 1.12.16 更新：路线/步频模拟授权预检 + 注入状态

- 路线模拟点击“开始模拟”前先检查模拟定位授权：
  - normal 版：提示去“开发者选项 → 选择模拟位置信息应用”选中本应用；
  - ADB 版：弹窗给出并复制 `adb shell appops set com.laoba.multitool android:mock_location allow`。
- 模拟页统计栏显示 **“定位注入: 正常/失败原因”**，可直接判断是没授权、Provider 被系统拒绝还是正常。
- 服务内部状态加 `volatile`，修复偶发“点了开始模拟但位置不动”的可见性问题。

> 重要限制：本应用只能模拟 **GPS/网络定位**，无法伪造手机硬件计步传感器（TYPE_STEP_COUNTER）。支付宝运动/蚂蚁森林等按系统计步传感器统计的步数，免 root 的普通应用无法写入；路线模拟里的“步频/步数”只是运动数据展示与位移速度换算，不会变成系统步数。


## 1.12.17：LSPosed 步数模拟（同一 APK，无需另装模块）

本应用同时是 LSPosed 模块：在目标运动 App 进程内 hook SensorManager 的 STEP_COUNTER/STEP_DETECTOR，按设定范围随机步频注入假的计步 SensorEvent；GPS/配速仍由本应用的路线模拟注入。两者配合可满足“里程 + 配速 + 步频”类跑步计划校验。

### 使用步骤
1. 安装本 APK（normal 或 adb 版均可）；
2. 打开 App → 左侧菜单 → **步数模拟(LSPosed)** → 勾选“启用步数模拟”，设置步频范围（例如 100~180，需落在目标 App 要求的 60~240 内）→ 保存；
3. 打开 **LSPosed 管理器 → 模块**，启用“老八 多功能版”；
4. 点“作用域”，勾选目标 App（支付宝 / 校园跑等）；
5. 强行停止目标 App 后重新打开（LSPosed 只在 App 启动时注入）；
6. 回本 App 用「路线模拟」注入 GPS：路线里程 ≥ 目标最低里程，配速填目标范围内（如 6.00 分钟/公里），开始模拟；
7. 用「运行诊断 → 模拟定位自检」确认 GPS 注入正常。

### 说明与限制
- 模块配置通过 `content://com.laoba.multitool.stepconfig` 读取，可在“步数模拟(LSPosed)”页修改，改完需重启目标 App；
- 仅对通过 Android SensorManager 读取计步的应用有效；使用 Health Connect、厂商健康数据或自建计步的应用可能无效；
- 部分 App 会校验传感器来源/行为风控，不保证 100% 通过；
- 若目标 App 步数仍为 0，可在 LSPosed 日志中搜索 “GoGoGo StepSim” 查看 hook 是否生效。


## 1.12.18：路线模拟配速/速度修正

- 修复后台/息屏时速度变慢：主循环原来把每 tick 的经过时间截断为最多 1 秒，系统节流导致实际间隔 2~5 秒时，模拟位移只有设定值的 1/2~1/5，配速变成 20'~30'/km；现在改为按真实经过时间补进度（允许一次跨多段）。
- 统计栏距离/配速改为按“速度 × 时间”计算，不再用步数×步幅，避免步频引擎抖动导致配速漂移。
- 统计栏新增显示当前速度（m/s 与 km/h），便于核对。
- 注意：按步频模式的速度 = 步频 ÷ 60 × 步幅，例如 180 步/分 × 0.75 m = 2.25 m/s（约 7'24"/km）；要固定配速请用“按配速”模式。


## 1.12.19：启动弹窗 / 模拟定位未生效修复

- 打开 App 就提示“模拟定位未生效”：原因是启动时 bindService 会创建 ServiceGo，而 onCreate 里立即初始化 TestProvider 和前台通知；未授权模拟定位时 addTestProvider 失败弹 Toast。现在改为**真正开始模拟/定位时才初始化**，打开 App 不再初始化、不再弹提示、也不再挂通知。
- NFC 每次启动弹授权引导：NFC 开启判断增加 Settings.Global/Secure 的 `nfc_on` 兜底，并记忆“上次检测到已开启”，避免 ROM 状态同步延迟误判；确认开着时完全不弹窗。
- 提醒：ADB 版仍需执行一次 `adb shell appops set com.laoba.multitool android:mock_location allow`；normal 版需在开发者选项选中本应用。现在只在开始模拟时检查并提示。


## 1.12.20：模拟状态页 + root 自动授权

- 新增菜单「模拟状态（是否生效）」页面（MockStatusActivity）：
  - 实时显示：模拟定位授权（AppOps）、开发者选项、定位注入状态、NFC 状态、NFC 自动开启权限、root 可用性、LSPosed 模块提示；
  - 每秒自动刷新，也可手动刷新；
  - 按钮：一键 root 授权、复制 ADB 命令、打开开发者选项、打开应用设置。
- 有 root 时，App 启动会自动补授权：`appops set <pkg> android:mock_location allow`、`pm grant <pkg> android.permission.WRITE_SECURE_SETTINGS`（normal 版）、`svc nfc enable`；成功会 Toast 提示。
- 授权持久性：appops/pm grant 在重启、覆盖安装后保留；卸载重装或 normal/adb 版本互换后需重新授权（root 会自动补）。


## 1.12.21：定位注入误报 & NFC 启动弹窗修复

- 路线页“定位注入失败”多为误报：fused provider 在多数 ROM 上无法添加（正常现象），旧代码把它的失败写进了错误状态。现在：
  - fused 添加失败不再记录为注入失败；
  - 每次重新初始化成功会清空旧错误；
  - 如果 GPS/network 真的失败，状态会带具体异常信息（如 `addTestProvider(gps): SecurityException...`），便于排查。
- 启动时不再自动弹 NFC 授权窗（只保留左侧菜单「NFC 自动开启」入口），NFC 检测/root 自动开启仍保留但不会打扰启动。


## 1.12.22：修复 gps provider is not a test provider

- 根因：`ensureTestProviders()` 用 `isProviderEnabled("gps")` 判断是否需要添加测试 Provider，但真实 GPS Provider 本来就是启用的，导致跳过 `addTestProvider`；随后 `setTestProviderLocation` 抛出 `gps provider is not a test provider`。
- 修复：改为跟踪“本应用是否已成功添加测试 Provider”（mGpsProviderReady / mNetworkProviderReady），首次注入时必定 add；系统移除后注入失败的 catch 里会标记未就绪并每 2 秒重试添加。


## 1.12.23：迁移到 libxposed 现代 API 102

- 依赖从旧版 `de.robv.android.xposed:api:82` 换成 `io.github.libxposed:api:102.0.0`（compileOnly）。
- 模块入口/元数据改为现代 API 规范：
  - `META-INF/xposed/java_init.list`：`com.laoba.multitool.xposed.StepSimModule`
  - `META-INF/xposed/module.prop`：`minApiVersion=101`、`targetApiVersion=102`
  - `META-INF/xposed/scope.list`：默认支付宝/微信/步道乐跑/运动世界校园
  - 移除旧的 `assets/xposed_init` 与 `xposedmodule/xposeddescription/xposedminversion` meta-data
- Hook 方式改为 `hook(method).intercept(chain -> ...)`；配置通过 `getRemotePreferences("step_sim")` 读取（StepSimActivity 保存的 enabled/cadence_min/cadence_max）。
- 需要支持 API 102 的 LSPosed 版本；启用模块后在作用域勾选目标 App，并重启目标 App。
