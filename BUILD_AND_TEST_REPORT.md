# 时寻 TimeSeek V1.0.0 构建、测试与交付报告

## 一、交付产物清单

所有产物已生成并完成校验，保存在开发环境的真实路径中：

| 产物 | 文件大小 | SHA-256 校验值 | 签名类型 | 本地路径 |
| :--- | :--- | :--- | :--- | :--- |
| **Release APK（推荐安装）** | **4.5 MB**（`4,672,962` bytes） | `34e8e61a4c07d50c21a35df27d5cd58b5d7cf7e54c78188fca215d2106b6aa66` | 自签名 Release（RSA 2048，APK Signature Scheme v3，已通过 `apksigner verify`） | `/home/antigravity/TimeSeek/deliverables/TimeSeek-v1.0.0-release.apk` |
| **Debug APK（备用）** | 64 MB（`67,064,114` bytes） | `7e9a71bc533cd7ce12f22b72abdb22d346e70e641a5034a9d244e52130e6f00c` | 标准 Android Debug 签名 | `/home/antigravity/TimeSeek/deliverables/TimeSeek-v1.0.0-debug.apk` |
| **完整 Android 源码压缩包** | 102 KB（`104,064` bytes） | `77729266b57833438b568ec3dea97b40f312790528585b666d4dd0ab9f80cb02` | 无（已剔除签名密钥、`local.properties` 与构建缓存） | `/home/antigravity/TimeSeek/deliverables/TimeSeek-v1.0.0-source.zip` |
| **校验清单** | 279 bytes | — | — | `/home/antigravity/TimeSeek/deliverables/SHA256SUMS.txt` |
| **项目说明文档** | — | — | — | `/home/antigravity/TimeSeek/README.md` |

> **说明**：Release APK 已启用 R8 代码压缩与资源裁剪，包名 `com.timeseek.app`，版本 `1.0.0`（`versionCode = 1`），`minSdk = 29`（Android 10），`targetSdk = 35`（Android 15），默认中文名称 `时寻`、英文名称 `TimeSeek`，可直接安装于 MEIZU 20（Flyme 12.6.0.0A）等 Android 10–15+ 设备。

---

## 二、构建与运行环境核查

- **OS**：Linux 6.18.65 (Ubuntu 24.04, x86_64)
- **JDK**：OpenJDK 21.0.13
- **Gradle**：8.8（已内置 `./gradlew` Wrapper）
- **AGP / Kotlin**：Android Gradle Plugin `8.6.1` / Kotlin `2.0.21`
- **Android SDK**：`compileSdk 35` / `build-tools 35.0.0`（含 `aapt2`、`zipalign`、`apksigner`）
- **核心依赖**：Jetpack Compose BOM `2024.10.01`（Material 3）、AndroidX Media3 `1.4.1`、AndroidX DataStore `1.1.1`、AndroidX AppCompat `1.7.0`
- **模拟器核查**：当前云端 VM **未安装 Android Emulator 与系统镜像，且无 `/dev/kvm` 硬件虚拟化设备**，因此无法在本环境启动真机或模拟器进行实机安装与 UI 回归测试（已在下方如实标注）。

---

## 三、应用权限清单（`aapt2 dump permissions` 实测结果）

Release APK 合并后的实际权限声明如下：

| 权限名称 | 适用版本 | 用途说明 |
| :--- | :--- | :--- |
| `android.permission.READ_MEDIA_VIDEO` | Android 13+（API 33+） | 读取本地已被 MediaStore 索引的视频元数据与播放 URI |
| `android.permission.READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+（API 34+） | 适配 Android 14+「仅允许访问部分照片和视频」授权模式 |
| `android.permission.READ_EXTERNAL_STORAGE`（`maxSdkVersion="32"`） | Android 10–12（API 29–32） | 兼容低版本读取本地视频元数据 |
| `com.timeseek.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | 系统内部 | AndroidX Core 自动生成的非导出广播保护签名权限（非用户敏感权限） |

**隐私红线验证**：
- 已确认合并清单中 **不存在** `INTERNET`、`ACCESS_NETWORK_STATE`、`MANAGE_EXTERNAL_STORAGE`、`WRITE_EXTERNAL_STORAGE` 或任何定位/相机/麦克风/后台服务权限。
- R8 ProGuard 规则已剔除 Release 包中的 `android.util.Log.v/d/i` 调用，生产代码不输出任何视频文件名、路径或 URI。

---

## 四、核心边界规则说明

1. **纯数字时长解析（`DurationParser`）**：
   - 仅允许 `0–9`，最多 6 位，不足 6 位左侧补零为 `HHMMSS`；
   - `735` 解析为 `07:35`（455 秒），绝不解释为 735 秒；
   - 分钟或秒数 `> 59`（如 `760`、`199`、`16000`）直接报错提示，不进位转换；
   - 空输入返回 `Empty`，不触发检索。
2. **统一整秒规则与精确/模糊匹配（`DurationFormatter` / `VideoSearchEngine`）**：
   - 统一整秒映射：`toDisplaySeconds(ms) = (ms.coerceAtLeast(0) + 500) / 1000`（标准四舍五入）；
   - **精确模式**：匹配所有显示时长等于目标时长的视频（等效原始毫秒 `[(targetMs - 500).coerceAtLeast(0), targetMs + 499]`）；
   - **模糊 / 自定义容差模式**：使用原始毫秒时长判断 `|durationMs - targetMs| <= toleranceMs`，包含上下边界，下限夹紧至 `0`。
3. **区间搜索边界规则**：
   - 严格不叠加任何容差；
   - 采用与精确搜索统一的显示整秒闭区间 `toDisplaySeconds(durationMs) in minSeconds..maxSeconds`（等效原始毫秒 `[(minMs - 500).coerceAtLeast(0), maxMs + 499]`），确保「最短 == 最长」时与精确搜索完全一致，且与界面展示时长所见即所得；
   - 最短时长 > 最长时长时明确提示反向区间错误，不返回错误结果；默认按时长升序，不展示目标差值。

---

## 五、测试与质量验收结果

### 5.1 自动化单元测试（全部通过）

执行命令：`./gradlew testDebugUnitTest testReleaseUnitTest lintDebug assembleRelease assembleDebug --no-daemon`

| 测试类 | 用例数 | 通过 | 失败/跳过 | 覆盖内容 |
| :--- | :---: | :---: | :---: | :--- |
| `DurationParserTest` | 10 | 10 | 0 | 全部 12 组标准示例、`735 != 735s`、非法秒/非法分/双非法、空输入、超长输入、非法字符、前导零与 `00:00`/`99:59:59` 边界、`sanitizeDigits` |
| `DurationFormatterTest` | 4 | 4 | 0 | 四舍五入毫秒边界（`499ms`/`500ms`/`454_499ms`/`454_500ms`）、格式化、正负差值展示、全容差与自定义容差序列化往返 |
| `VideoSearchEngineTest` | 10 | 10 | 0 | 精确匹配、全 7 档模糊容差毫秒闭区间边界、自定义秒/分容差、规格示例接近度排序、同差值新日期优先稳定排序、0 下限夹紧、区间搜索与反向区间、5 种排序、无结果、10,000 条视频规模检索 |
| `MainViewModelTest` | 7 | 7 | 0 | 连续快速输入防抖、仅唯一结果主动提交才触发自动播放（输入过程不误播）、返回保留状态、容差持久化与即时刷新、权限拒绝/部分授权/撤销、外部删除刷新、非法输入不误查、区间模式 |
| **合计（Debug & Release 均通过）** | **31** | **31** | **0** | **100% 通过，0 失败，0 跳过** |

### 5.2 静态检查与签名校验

- **Kotlin 编译**：0 errors，0 warnings（Debug & Release）。
- **Android Lint**：`lintDebug` 与 `lintVitalRelease` 均通过（0 errors）。
- **APK 签名校验**：`apksigner verify --min-sdk-version 29 --max-sdk-version 35 --verbose` 返回 `Verifies`（APK Signature Scheme v3，RSA-2048，证书 SHA-256：`bba045083482d4edce073e17e300a9dbb9d5b263fa01b0f811bd504dc008be26`）。

### 5.3 未能在本环境执行的实机/模拟器测试（如实记录）

由于当前云端环境缺少 Android Emulator、系统镜像及 `/dev/kvm`，以下依赖真机或模拟器的端到端项目尚未实际运行，需在你安装到 **MEIZU 20（Flyme 12.6.0.0A）** 后实测确认：
- 真机 MediaStore 实际视频读取与缩略图解码表现；
- Flyme 12 权限弹窗流程（含 Android 14+「选择部分视频」授权体验）；
- Media3 真机硬解播放、横竖屏旋转与 Flyme 全面屏手势区适配；
- 真机深浅色模式及中英文切换后的重启/过渡体验；
- 真机系统分享面板调起微信/其他应用。

---

## 六、已知问题与后续优化建议

### 已知问题 / 限制
1. **自签名证书**：当前 Release APK 使用本次构建生成的自签名 Release 密钥，安装时 Flyme 安全检测会提示“未知来源/非应用商店安装包”，属于侧载 APK 正常现象，确认信任安装即可。
2. **仅检索 MediaStore 已索引视频**：V1.0 按需求严格遵循最小权限原则，不访问系统私密相册、保密柜或包含 `.nomedia` 的未索引目录。
3. **无实机冒烟测试**：受云端 VM 无 KVM/模拟器限制，尚未在真实 Flyme 12 设备上跑通交互流。

### 后续优化建议（V1.1+）
1. **按相册/文件夹过滤**：支持在搜索页勾选仅搜索相机、录屏、微信或下载目录。
2. **常用时长快捷胶囊 / 最近搜索历史**：一键复用高频检索时长（可设开关，注重隐私随时清空）。
3. **真机 UI 自动化测试**：在有真机/模拟器的环境补充 Compose Instrumented Test，并用 ffmpeg 生成多档位测试视频做端到端回归。
4. **隐私隐藏目录扩展（如后续需要）**：在用户主动开启时，通过系统 SAF 授权单独的 `.nomedia` 文件夹，兼顾零高危权限与隐私收纳。
