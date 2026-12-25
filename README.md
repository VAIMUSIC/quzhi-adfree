# 趣智去广告（quzhi-adfree）

<p align="center">
  <img src="docs/icon.png" width="150" alt="icon">
</p>

一个针对 **趣智校园**（`com.klcxkj.zqxy`）的 LSPosed 去广告模块。

> 仅用于学习、研究与个人设备使用。本仓库只包含模块自己的代码，**不包含**目标 App 的 APK、
> 反编译产物或任何资源。

## 功能

- 开屏广告（TopOn `ATSplashAd`）
- 插屏广告（TopOn `ATInterstitial`，含开屏页、洗澡结束页、充值前等入口）
- 信息流 / 原生广告、激励视频（TopOn `ATNative` / `ATRewardVideoAd`）
- 首页 Banner 轮播、活动推荐卡片
- 「每天赚(省)点零花钱」任务广告区
- 任务中心页的福利任务与穿山甲信息流
- 穿山甲（Pangle）信息流、全屏视频
- 聚推、天目悬浮、依凡浮窗、开赚浮窗、JGXF 服务广告
- 标题栏广告位、浮窗广告

拦截时会给 App 的插屏流程补发 `onInterstitialAdLoaded → onInterstitialAdShow → onInterstitialAdClose`
回调，所以不会卡在“等广告加载”。激励视频、任务广告都被拦掉后，「看视频赚趣智币」之类的任务入口
也会一并隐藏。

## 支持版本

| App | 包名 | 版本 | 状态 |
| --- | --- | --- | --- |
| 趣智校园 | `com.klcxkj.zqxy` | 6.5.32 / 6.5.31 | ✅ 已验证 |

hook 的目标类是 R8 混淆后的名字（见下文）。**App 更新后类名/开关可能变化，模块会失效或需要重新适配**；
其它版本未验证。

## 安装与使用

1. 安装并启用 LSPosed（Zygisk 版）。
2. 安装本模块 APK。
3. 打开 **LSPosed 管理器 → 模块 → 趣智去广告**，启用它并把作用域勾选为「趣智校园」。
4. 强行停止并重新打开趣智校园。

> 从 v1.3 及更早版本升级：v1.4 起包名改为 `io.github.vaimusic.zqxyadfree`，
> 需要先卸载旧的 `com.dshgo.zqxyadfree`，再安装新包并重新启用、重新勾选作用域。

装好后桌面会出现「趣智去广告」图标：里面可以看已拦截的广告位、启用步骤，以及
「打开 LSPosed 管理器」/「打开趣智校园」两个按钮。

## 原理

> 6.5.32 起目标 App 新增了章鱼广告（Octopus，`com.octopus.ad.AdActivity`），并把 TopOn 包装类改名/加固。
> v1.5 改为不依赖 `em.h` 是否存在：即使旧类找不到，也会在 Activity 层面直接结束广告 SDK 页面、按资源 ID
> 隐藏首页新广告位，并扫描视图树隐藏广告 SDK 控件。

模块运行在趣智校园进程内，在 Application / Activity 创建时找到目标 ClassLoader 并安装 hook：

| 目标（混淆名） | 处理 |
| --- | --- |
| `em.h` — TopOn 广告管理器 | `E()` 开屏：拦截并触发监听器的“无广告”回调；`F()`/`P()` 原生信息流：跳过；`K()`/`Q()`/`S()` 插屏：拦截并补发 loaded/show/close 回调；`L()`/`M()`/`X()`/`Y()` 插屏：跳过；`R()` 激励视频：拦截 |
| `ao.f` — 广告位功能开关 | 23 个开关方法 `A C D a d e f g h i j k l m n o p q t u v w y` 强制返回 `false` |
| `ao.j` — 首页配置数据 | `u()`（Banner 列表）、`s()`（活动列表）返回空列表 |
| `ao.y0` — 广告空间/服务广告 | `K()`/`L()`/`M()` 跳过；`h()`（广告链）返回空列表 |
| `em.g` / `em.c` / `em.b` / `em.k` | 天目悬浮、聚推、开赚浮窗、依凡浮窗入口设为空操作 |
| `fm.a` — 穿山甲（Pangle） | `n()`/`o()` 信息流、`s()`/`t()`/`u()` 全屏视频设为空操作 |
| 界面兜底 | Activity `onResume` 后按资源 id 隐藏广告容器（`home_task_adv_layout`、`home_activity_rv`、`home_hz_parent_layout`、`task_adv_module_layout` 等） |

> 这些类名/方法名来自对 6.5.31 版安装包的分析，仅用于说明适配点。模块通过反射按名称定位，
> 只用到了名称与调用约定，没有复制 App 的代码。

### v1.5 通用层

| 策略 | 处理 |
| --- | --- |
| 广告 Activity | Activity `onCreate` / `onResume` 命中 `com.octopus.ad.`、`com.anythink.`、`com.bytedance.sdk.openadsdk.`、`com.qq.e.`、`com.kwad.` 等广告 SDK 命名空间时，立即 `setResult(CANCELED)` + `finish()` |
| 首页新广告位 | 6.5.32 的资源 ID：`home_banner_view`、`home_banner_iv`、`home_adv_channel_vp`、`home_adv_coin_layout`、`home_hz_container_layout`、`home_title_jt_adv_iv` 等全部隐藏 |
| 其它页广告 | 公寓洗澡页 `yf_text_link_adv_layout`、饮水/充电/设备页、我的/钱包/客服标题栏、聚推/天目/原生广告外框 |
| 广告控件兜底 | 遍历界面视图树，广告 SDK 命名空间下的控件直接 `GONE` |
| 广告刷新兜底 | MainActivity 运行期间每 1 秒扫描一次；`View.setVisibility(VISIBLE)` 命中广告 id 时直接改为 `GONE`，防止首页数据回来后广告重新显示 |

## 构建

需要：

- JDK 8+（`javac`、`java`）
- Android SDK 的一个 `android.jar`（API ≥ 21，原工程使用 API 23 的 jar）
- Android build-tools：`aapt`、`zipalign`、`apksigner`
- `d8`（build-tools 自带）或 R8 jar
- Xposed API 82 的 jar（`de.robv.android.xposed:api:82`）

先准备 Xposed API jar（不随仓库提交）：

```bash
curl -L -o libs/xposed-api-82.jar \
  https://maven.aliyun.com/repository/public/de/robv/android/xposed/api/82/api-82.jar
```

然后构建（按本机路径改 `ANDROID_JAR` / `R8_JAR`）：

```bash
ANDROID_JAR=/path/to/android.jar \
R8_JAR=/path/to/r8.jar \
./build.sh
```

产物：`build/zqxy-adfree.apk`。

可用环境变量：`ANDROID_JAR`、`AAPT`、`ZIPALIGN`、`APKSIGNER`、`D8`、`R8_JAR`、`XPOSED_API_JAR`、
`KEYSTORE`、`KS_PASS`、`KEY_ALIAS`、`KEY_PASS`。未指定 keystore 时使用 `~/.android/debug.keystore`
（调试签名，仅供自用/测试）。

## 仓库结构

```
.
├── AndroidManifest.xml
├── assets/xposed_init          # LSPosed 入口类
├── build.sh                    # 构建脚本
├── docs/icon.png
├── libs/                       # 放 Xposed API jar（不提交）
├── res/                        # 图标、布局、文案资源
└── src/io/github/vaimusic/zqxyadfree/
    ├── XposedInit.java         # hook 逻辑
    └── MainActivity.java       # 模块界面
```

## 更新日志

见 [CHANGELOG.md](CHANGELOG.md)。

## 免责声明

- 仅供学习与安全研究使用，请在属于你自己的设备上使用。
- 使用本模块会让目标 App 的部分广告收入消失，也可能违反其用户协议；由此产生的任何风险由使用者自行承担。
- 本项目与「趣智校园」的开发方没有任何关联，也未获得其授权或认可。
- 不得用于商业用途或恶意用途；如果相关权利人认为不妥，请联系删除。
- 本软件按“现状”提供，不提供任何形式的担保。

## 许可证

[MIT](LICENSE)
