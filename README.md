# VeraDroid Mini for Kobo Clara BW（深度优化全量版）

将 **VeraDroid Mini** 深度适配并优化到 **Kobo Clara BW（N365）**，用于流畅运行纯官方 **微信读书墨水屏版**。Android 7.1.1 在 Kobo 原厂内核上从独立 ext4 镜像启动，通过 NickelMenu 一键进入阅读，退出即返回 Kobo 原生界面。

> **免责声明**：本项目仅为个人折腾与技术思路分享，仅供学习与参考，与 Rakuten Kobo、腾讯微信读书及上游 VeraDroid 官方无任何隶属关系。不同设备批次、固件版本和软件环境可能存在差异，**运行效果、数据安全、账号风险及一切可能引发的设备问题均由使用者自行承担**。操作前请务必备份重要书籍与个人数据。

> **免编译、免折腾原包**：已在 [Releases](https://github.com/Intothevoidgithub/VeraDroid_Mini_Kobo_BW/releases) 提供**一次性全量安装包**。只要你的 Kobo 已装好 NickelMenu，下载 Release 压缩包 + 自备纯官方微信读书 APK 即可直接安装使用。

---

## 本版相比原版做了哪些核心优化？

| 模块 | 原版痛点 | 本版优化效果 |
| :--- | :--- | :--- |
| **全新极简控制面板（`QuickPanel`）** | 旧面板冗杂、拉起慢、反色易失效、无连接状态 | 仅 **17 KB** 的独立原生面板：顶栏 24h 时钟 + 电量，独立亮度/暖光滑条，底部四键支持 **Wi-Fi 实时连接状态 + 当前 SSID**、`Wi-Fi 设置`、**系统级全局反色（夜间阅读）** 和 `返回 Kobo` |
| **右上角常驻电量角标（`BatteryHud`）** | 全屏阅读时看不到实时电量 | 内嵌轻量级右上角电量悬浮角标，完全触摸穿透、零轮询（仅电量变化时重绘），打开控制面板自动隐藏；创建 `DISABLE_BATTERY_HUD` 可一键关闭 |
| **安卓内 Wi-Fi 管理** | 休眠唤醒后 Wi-Fi 必断网（卡 31 秒拿不到 IP）；控制面板只有开/关，无法选网或输密码 | 补齐 Clara BW MTK 芯片 `wmt_dbg` LPBK 硬件复位时序，关联成功后再跑 DHCP，唤醒 10 秒内稳连；内置仅 **15 KB** 的极简原生 **`MiniWifi`**（支持扫网、中文 SSID、调用 `VeraIME` 输密码、忘记网络、**一键「重置芯片」**，零后台常驻） |
| **透明屏保与真深度休眠** | `fbink-img` 缺 MTK 刷新指令不显图；锁泄漏或挂起失败引发假唤醒，待机掉电极快 | `fbink-img -b` + 新版 `fbink GC16` 接力实现透明屏保叠书页；修复锁检测、Wi-Fi 竞态与挂起失败假唤醒循环，实测连续深度待机 **13.8 小时仅掉电 1%** |
| **评论区字库补全与墨色调优** | 精简镜像缺 emoji/符号字库导致评论区 `□` 方块；线性对比度 + 长全刷间隔导致字色偏淡不匀 | 内置开源黑白矢量 `NotoEmoji` + `NotoSansSymbols2` 自动补全系统回退字库；调优 `KFB_CONTRAST=1.25 / KFB_FLASH=6 / KFB_SETTLE=25` 让墨水屏文字笔画更均匀深黑；同步启用系统级 24 小时制（微读自动同步） |
| **宿主极致精简与流畅度** | 单核 1 GHz / 448 MB RAM 后台轮询频繁、保留手机向逻辑 | 跳过加载 7 个闲置旧面板/蓝牙/MTP/统计模块，看门狗唤醒降频 67%（30s）；离线清理手机向动画/传感器配置；原生 Binder 极速拉起微读与面板；保留 `:seg` 防开书卡顿 |

---

## 适用环境与准备

- **机型**：Kobo Clara BW **`N365`**（设备代码 `391`，Linux `4.9.77` 内核；已在固件 `4.46.23836` 完整验证，现已**放宽精确固件版本号硬限制**，不再强制要求恰好为 `4.46.23836`，改为直接校验 `4.9.77` 内核及 `hwtcon`/`binder`/`ashmem`/`uinput` 运行条件；**注意**：2025 改款 **`P365` / `Spa BW TPV`** 设备码为 `395`，与 `N365` 主板/触控/电源固件不同，暂未适配）
- **存储空间**：设备至少保留 **2.5 GiB** 可用空间
- **前置组件**：已安装 [NickelMenu](https://github.com/pgaskin/NickelMenu)
- **自备 APK**：自行下载纯官方 **微信读书墨水屏版** APK（包名 `com.tencent.weread.eink`，需含 `armeabi-v7a`；推荐 `2.1.2` 及以上纯官方版本，**请勿使用来历不明的修改版**）

---

## 一次性全量安装教程（3 步完成）

### 第 1 步：下载全量包并解压
前往本仓库 [Releases](https://github.com/Intothevoidgithub/VeraDroid_Mini_Kobo_BW/releases) 下载 `VeraDroid-ClaraBW-Mini-v0.3.0-full.zip`，在电脑上解压。

解压后会看到：
- `.adds/`（包含 NickelMenu 入口、完整 Android 7.1.1 底座、优化脚本、`QuickPanel.apk`、`MiniWifi.apk`、黑白 emoji/符号回退字库、内置透明屏保图）
- `install-macos.sh`（macOS / Linux 一键安装脚本）
- `install-windows.ps1`（Windows 一键安装脚本）

### 第 2 步：写入 Kobo（任选一种方式）

#### 方式 A：一键脚本安装（推荐，macOS 自动清理 `._` 隐藏文件）
先用 USB 连接 Kobo 并在设备上点「连接」：

- **macOS / Linux**：在解压目录打开终端执行（把 `/path/to/WeRead.apk` 换成你下载的官方微信读书 APK 路径）：
  ```sh
  sh install-macos.sh /path/to/WeRead.apk
  ```
- **Windows（PowerShell）**：在解压目录打开 PowerShell 执行：
  ```powershell
  .\install-windows.ps1 -WeReadApk "C:\path\to\WeRead.apk"
  ```

#### 方式 B：手动拖拽复制（零命令行）
> ⚠️ **macOS 用户注意**：请**不要**直接把整个 `.adds` 文件夹拖到 `KOBOeReader` 根目录并点「替换」——macOS 访达的“替换”会清空你原有的 `.adds/nm`（NickelMenu）和 KOReader！请按下面步骤**进入 `.adds` 内部逐项复制**：

1. 用 USB 连接 Kobo，打开 `KOBOeReader` 盘根目录（macOS 在访达中按 `Cmd + Shift + .` 显示隐藏目录 `.adds`）；
2. 打开解压出来的 `.adds` 文件夹，把里面的两项分别复制到 Kobo 原有的 `.adds` 对应位置：
   - 把 **`.adds/Veradroid-ClaraBW-Mini`** 整个文件夹 → 复制进 `KOBOeReader/.adds/` 目录内；
   - 把 **`.adds/nm/veradroid_clara_bw_mini`** 这个文件 → 复制进 `KOBOeReader/.adds/nm/` 目录内（不会影响你原有的其他菜单项与插件）；
3. 把你下载的纯官方微信读书墨水屏版 APK 重命名为 **`WeRead.apk`**，放进：
   ```text
   KOBOeReader/.adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk
   ```

### 第 3 步：首次启动
1. **安全弹出 USB** 并拔线（如在 Kobo 原系统已连好 Wi-Fi 更佳）；
2. 在 Kobo 主界面打开右下角 **NickelMenu → `Mini - 微信读书`**；
3. 首次启动会自动创建约 2 GiB 的独立 ext4 系统镜像，并自动安装 `QuickPanel.apk`、`MiniWifi.apk` 与 `WeRead.apk`，耗时约 **2–4 分钟**，请保持开盖等待进度条完成进入微信读书。

---

## 预编译策略

Mini 复用 Android 已有的编译结果。正常启动、阅读和充电休眠时，Mini 不会主动强制编译微信读书，也不再于启动后定时编译面板、输入法和 Wi-Fi 工具。

如果当前 APK 尚无可用的预编译代码，可以在 `.adds/Veradroid-ClaraBW-Mini/` 下手动创建空文件 `COMPILE_WEREAD_ONCE`。保持电量充足并开盖，启动 Mini 后可能需要等待 10 分钟。已有 `speed-profile`、`speed` 或 `everything` 时自动跳过。微读在编译期间重新运行、内存不足或超时都可能导致中止。默认不需要此步骤。

`logs/performance.log` 记录当前模式。若主动触发过编译，需同时检查 `logs/weread-compile.log` 中本轮是否有 `-> ok` 和 `Success`，失败后仍可能看到旧模式。

---

## 日常使用指南

### 1. 手势与控制面板
- **从顶部下滑**打开简版控制面板（顶栏显示 24 小时制时间与电量）。点按或左右拖动两条细线调节亮度和暖光，点右上角 × 或面板下方关闭。
- **沿屏幕边缘上下滑动**仍可调节前光。默认竖屏左侧调暖光，右侧调亮度。
- 底部四键：**Wi-Fi 已连 / 未连 / 切换中 / 关**（已连时下方显示当前 Wi-Fi 名称，点击开关 Wi-Fi）、**Wi-Fi 设置**（打开选网工具）、**反色 开 / 关**（一键切换系统级夜间黑底白字并全刷清残影）、**返回 Kobo**（或长按电源键约 1.5 秒强制返回）。
- **右上角常驻电量角标**：默认自动开启，完全触摸穿透，下拉面板时自动避让；如需关闭，在 `.adds/Veradroid-ClaraBW-Mini/` 下新建空文件 `DISABLE_BATTERY_HUD` 即可。
- **底部正中上滑**：Android 返回键（退出书页 / 关闭弹窗）。
- **自动休眠**默认从微读就绪、唤醒或最近一次松开屏幕开始计时。15 分钟无触控后关闭前光，显示屏保。时钟刷新和后台同步不会延长计时。手指仍按在屏幕上时暂缓。
- **合盖或短按电源键**可以立即进入同一套休眠流程。传输或安装期间先显示屏保，任务结束后再冻结 Android。断开 USB 且硬件允许时进入 `mem` 挂起。开盖或短按电源键唤醒。

### 2. 在安卓内选 Wi-Fi & 解决 Kobo Wi-Fi 假死
1. 顶部下滑打开控制面板 → 点 **`Wi-Fi 设置`**，即可打开极简原生的「Wi-Fi 连接管理」；
2. 点击已保存网络直接连接；点击新网络自动唤起 `VeraIME` 键盘输入密码（支持中文 Wi-Fi 名与隐藏网络「手动添加」）；长按已保存网络可改密码或忘记；
3. 如果 Kobo 的 MTK Wi-Fi 芯片出现搜不到或顽固连不上的情况，直接点上方 **「重置芯片」**（会执行完整的硬件级 LPBK 复位并重新扫描）；
4. 用完点右上角 **「返回阅读」** 即立刻退出并释放内存，平时零后台驻留。

### 3. 更换自定义透明屏保
- 默认已内置一张透明屏保图：`.adds/Veradroid-ClaraBW-Mini/screensaver/custom_transparent.png`；
- 如需换自己的图：准备任意带透明通道（RGBA）的 PNG，放到 `.adds/Veradroid-ClaraBW-Mini/screensaver/`（删掉旧图即可）；
- 也可用仓库附带脚本自动缩放到 Clara BW 原生分辨率 `1072×1448`：
  ```sh
  python3 tools/install/make-transparent-saver.py input.png custom_transparent.png --align bottom-right
  ```
- 要切换屏保模式，可临时启用下文的备用面板，在「更多设置」里更改。

### 4. 以后怎么无痛升级官方微信读书？
1. 返回 Kobo 连上 USB，把新版本**纯官方**微信读书墨水屏版 APK 重命名为 `WeRead.apk`，放入 `.adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk`；
2. 弹出 USB 重新进入 `Mini - 微信读书`，系统会自动覆盖安装（**保留登录态与本地书架**）、自动清理安装包并重新应用组件精简；
3. 正常进入微读即可。升级后是否预编译可参考上文。

---

## 常见问题（FAQ）

- **Q：启动时提示「VeraDroid：内核模块加载失败」怎么排查？**
  - 请先确认三件事：① 是否把压缩包里 `.adds/Veradroid-ClaraBW-Mini/` 根目录的空标记文件 `CLARA_BW_EXPERIMENTAL` 与 `CLARA_BW_MINI` 也完整复制进去了（未多套一层目录）；② 设备是否为 **`N365`（设备码 `391`）** 而非 2025 改款 `P365`（设备码 `395`）或其他 Kobo 机型；③ 若使用较早发布的包遇到旧固件被拒，请更新到最新 Release（已放宽 `4.46.23836` 精确固件号限制，改为按 `4.9.77` 内核能力放行）。具体原因可查看 `.adds/Veradroid-ClaraBW-Mini/logs/veradroid.log` 最后几行。
- **Q：会修改微信读书 APK 吗？有没有封号风险？**
  - **不会**。本方案全程不解包、不注入、不重签名微信读书 APK，使用的是你自行下载的纯官方安装包。
- **Q：如果某次休眠后难以唤醒怎么排查？**
  - 可查看 `.adds/Veradroid-ClaraBW-Mini/logs/standby.log` 与 `veradroid.log`。如需临时禁用 `mem` 深睡，可在 `.adds/Veradroid-ClaraBW-Mini/` 创建空文件 `DISABLE_MINI_SUSPEND`。
- **Q：想换回原版控制面板怎么办？**
  - 在 `.adds/Veradroid-ClaraBW-Mini/` 新建空文件 `DISABLE_QUICK_PANEL`，下次启动就使用旧的 Kobo 面板。删除此标记可恢复简版。新面板未安装或校验失败时也会使用旧面板。
- **Q：如何彻底卸载？**
  - 返回 Kobo 连接 USB，删除 `.adds/Veradroid-ClaraBW-Mini/` 和 `.adds/nm/veradroid_clara_bw_mini` 即可，不残留任何原系统改动。

---

## 进阶：从源码自行构建（开发者）

简版面板源码位于 `android/QuickPanel/`。如需重建，设置 `JAVA_HOME`（JDK 17）、`ANDROID_JAR`（API 25 的 android.jar）和 `BUILD_TOOLS`（Android Build Tools 34 目录），运行 `sh tools/kobo/build-quick-panel.sh`。首次构建会生成独立签名密钥，默认保存在 `build/quick-signing/`。请私下备份，升级面板时复用，不要提交或发布私钥。构建输出的 `QuickPanel.apk` 与 `boot/QuickPanel.sha256` 需要配套使用。

以下命令从上游发行包组装 Mini。

```sh
INPUTS="/path/to/downloads"
git clone https://github.com/NiLuJe/FBInk.git build/fbink
git -C build/fbink checkout bab62e96716ef978dab52048eb4d1c79a8eecfa7
git -C build/fbink submodule update --init --recursive
FBINK_DIR="$PWD/build/fbink" sh tools/kobo/build-clara-bw-epd.sh
python3 tools/kobo/make-clara-bw-mini.py \
  "$INPUTS/Veradroid-Libra2-1.3.3-full.zip" \
  "$INPUTS/veradroid-mini-pw6-0.1.0.tar.gz" build/clara-bw-mini \
  --epd build/clara-bw-host/veradroid-epd
```

---

## 上游致谢与开源许可

- **VeraDroid / VeraDroid Mini**：ajie（xyc0677）· [VeraDroid](https://github.com/xyc0677/veradroid) · [VeraDroid Mini](https://veradroid.wenjin.jp/mini)
- **Kobo 宿主移植基线**：scokyfei · [Veradroid-Libra2](https://github.com/scokyfei/Veradroid-Libra2)
- **显示、Wi-Fi 时序与入口参考**：[FBInk](https://github.com/NiLuJe/FBInk) · [KOReader](https://github.com/koreader/koreader) · [NickelMenu](https://github.com/pgaskin/NickelMenu)
- 本仓库代码遵循 **GPL-3.0-or-later**（详见 [LICENSE](LICENSE)、[NOTICE](NOTICE)、[THIRD_PARTY.md](THIRD_PARTY.md)）。**本仓库及 Release 均不包含任何第三方微信读书 APK 或个人账号/登录数据。**
