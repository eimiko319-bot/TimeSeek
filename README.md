# 时寻 · TimeSeek (v1.0.0)

**时寻（TimeSeek）** 是一款原生 Android 本地视频时长搜索工具，遵循极简、轻量、快速、纯离线、隐私友好的设计原则。

用户只需通过数字键盘输入连续数字（无需冒号或单位），即可按精确时长、模糊容差或区间范围快速检索本地相册中已被系统索引的视频，并直接内置全屏播放或调用系统分享。

---

## 直接下载安装（Android 10+）

- **Release APK（v1.0.0，4.5 MB）**：[点击下载 TimeSeek-v1.0.0-release.apk](https://github.com/eimiko319-bot/TimeSeek/raw/v1.0.0/releases/TimeSeek-v1.0.0-release.apk)
- **SHA-256 校验值**：`34e8e61a4c07d50c21a35df27d5cd58b5d7cf7e54c78188fca215d2106b6aa66`
- **包名 / 版本**：`com.timeseek.app` / `v1.0.0`（`minSdk 29`，`targetSdk 35`）

---

## 核心特性

1. **纯数字从右向左时长输入**
   - 最多 6 位数字（`HHMMSS`），不足 6 位自动左侧补零：
     - `7` → `00:07`
     - `735` → `07:35`（7 分 35 秒，绝不误判为 735 秒）
     - `10230` → `01:02:30`
   - 保留原始数字输入，独立实时显示格式化结果。
   - 严格校验分钟/秒数必须在 `00–59` 之间，对 `760`、`199` 等非法输入给出明确提示且不擅自进位。

2. **精确搜索与模糊容差搜索**
   - 预设容差：精确、`±1秒`（默认）、`±3秒`、`±5秒`、`±10秒`、`±20秒`、`±30秒`、`±1分钟`，并支持**自定义容差**（按秒或分钟设置）。
   - **统一整秒显示与精确匹配规则**：将 MediaStore 原始毫秒时长按四舍五入（`(durationMs + 500) / 1000`）映射为显示整秒；精确模式匹配所有显示时长等于目标时长的视频（即 `[targetMs - 500, targetMs + 499]`，下限不低于 `0`）。
   - **模糊匹配规则**：基于 MediaStore 原始毫秒时长计算绝对差值 `|durationMs - targetMs| <= toleranceMs`，包含上下边界，下限不低于 `0`。
   - 自动记住上次选择的容差，并在界面实时展示实际搜索范围。

3. **独立区间搜索模式**
   - 提供「最短时长」「最长时长」两个纯数字输入框，同样遵循纯数字右对齐解析规则。
   - 严格按照输入区间检索，**不额外叠加搜索容差**。
   - 边界判断与精确匹配保持统一，采用显示整秒闭区间 `[minSeconds, maxSeconds]`（等效原始毫秒 `[(minMs - 500).coerceAtLeast(0), maxMs + 499]`），确保当 `最短 == 最长` 时与精确搜索行为完全一致。
   - 明确拦截反向区间（最短 > 最长）、空输入与非法时间。
   - 区间模式默认按视频时长升序排列，不展示无意义的目标差值。

4. **结果展示、排序与内置播放**
   - 展示缩略图、文件名、时长、与目标时长的差值（单时长模式）、所在相册/文件夹与日期。
   - 支持 5 种排序：匹配程度优先（差值相同时最新优先并按 ID 稳定排序）、视频时长升序、视频时长降序、最新优先、最旧优先。
   - 点击结果直接进入基于 AndroidX Media3 的全屏内置播放器（播放/暂停、进度拖动、横竖屏切换、系统分享、异常容错），返回后保留搜索条件、结果与列表滚动位置。
   - 设置中支持「仅找到一个视频时自动播放」（默认关闭，仅在用户主动提交搜索且结果唯一时触发）。

5. **极简隐私与权限控制**
   - **零网络权限**：不申请 `INTERNET` 或 `ACCESS_NETWORK_STATE`，无广告、无账号、无云服务、无遥测。
   - 适配 Android 10–15+ 最小化视频读取权限（含 Android 14+ 部分媒体授权 `READ_MEDIA_VISUAL_USER_SELECTED`）。
   - 只读 MediaStore 元数据，不修改、移动、删除或重编码视频，不将视频名或路径写入生产日志。

---

## 技术栈

- **语言**：Kotlin 2.0.21
- **界面**：Jetpack Compose + Material 3（品牌主题色：暮影鸢尾紫 `#5C4B94`，支持浅色/深色/跟随系统、简体中文/英文）
- **媒体元数据**：Android `MediaStore` + `ContentObserver` + 原生 `ContentResolver.loadThumbnail`（带内存上限 `LruCache`）
- **播放器**：AndroidX Media3 (`media3-exoplayer`, `media3-ui`)
- **偏好持久化**：AndroidX DataStore Preferences
- **SDK**：`minSdk = 29` (Android 10) / `compileSdk = 35` / `targetSdk = 35`

---

## 本地构建与测试命令

```bash
# 运行全部单元测试（Debug + Release）
./gradlew testDebugUnitTest testReleaseUnitTest

# 运行 Android Lint 静态检查
./gradlew lintDebug

# 编译 Debug APK
./gradlew assembleDebug

# 编译 Release APK（需在项目根目录配置 keystore.properties）
./gradlew assembleRelease
```

---

## 开源许可

本应用仅使用了 Kotlin 与 AndroidX 官方开源组件（均采用 Apache License 2.0）。
