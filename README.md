# VeraDroid Mini for Kobo Clara BW（深度优化全量版）

将 **VeraDroid Mini** 深度适配并优化到 **Kobo Clara BW（N365）**，用于流畅运行纯官方 **微信读书墨水屏版**。Android 7.1.1 在 Kobo 原厂内核上从独立 ext4 镜像启动，通过 NickelMenu 一键进入阅读，退出即返回 Kobo 原生界面。

> **免编译、免折腾原包**：已在 [Releases](https://github.com/Intothevoidgithub/VeraDroid_Mini_Kobo_BW/releases) 提供**一次性全量安装包**。只要你的 Kobo 已装好 NickelMenu，下载 Release 压缩包 + 自备纯官方微信读书 APK 即可直接安装使用。

---

## 本版相比原版做了哪些核心优化？

| 模块 | 原版痛点 | 本版优化效果 |
| :--- | :--- | :--- |
| **下拉控制面板** | 走 `am start` 拉起 JVM 耗时 **5.2 秒**；写着「返回 Kindle」；「封面屏保」按钮无效 | 改用原生 C++ `service call` Binder 直连，下拉耗时降至 **~0.14 秒**；文案改为 **「返回 Kobo >」**；无效按钮改为 **「wifi设置」** 并置顶到 Wi-Fi 开关旁，「方向」移入更多设置 |
| **安卓内 Wi-Fi 管理** | 休眠唤醒后 Wi-Fi 必断网（卡 31 秒拿不到 IP）；控制面板只有开/关，无法选网或输密码 | 补齐 Clara BW MTK 芯片 `wmt_dbg` LPBK 硬件复位时序，关联成功后再跑 DHCP，唤醒 10 秒内稳连；内置仅 **15 KB** 的极简原生 **`MiniWifi`**（支持扫网、中文 SSID、调用 `VeraIME` 输密码、忘记网络、**一键「重置芯片」**，零后台常驻） |
| **透明屏保** | Clara BW 上 `fbink-img` 缺少 MTK `hwtcon` 刷新指令，开启透明屏保不显示图片 | 改为 `fbink-img -b` 透明混合写显存 + 新版 `fbink -w -s -W GC16` MTK 刷新接力；内置 1072×1448 透明 PNG 屏保示例，合盖/按电源键直接叠在当前书页上 |
| **待机深度休眠** | 编译锁泄漏导致无法冻结 Android 与挂起，待机一晚掉电可达 60% | 修复 `sleep_transfer_busy()` 锁检测并增强 MTK `mem` 挂起重试与误唤醒重睡；实测息屏 3–4 秒即进入真 `mem` 深度休眠 |
| **流畅度与墨水屏去手机化** | 单核 1 GHz / 448 MB RAM 卡顿、保留手机动画/传感器/自检逻辑 | 离线清理手机向动画/传感器/Daydream/验证器配置；声明墨水屏无手机硬件特性；调优 MT8113T `interactive` 升频策略与 `30 Hz` VSYNC；保持 16 阶灰度清晰波形（封面与文字清晰无残缺）；保护控制面板进程防杀；屏蔽腾讯远程配置噪声域名 |
| **官方 APK 无痛升级** | 升级微信读书后退回解释执行变卡 | **绝不修改/重打包微信读书 APK（纯官方包防封号）**；升级新版官方 APK 放入 `apps/` 后自动覆盖安装、重新应用组件精简，并在积累热点后自动触发一次性 `speed-profile` 编译 |

---

## 适用环境与准备

- **机型**：Kobo Clara BW（`N365` / 设备代码 `391` / 已在固件 `4.46.23836` 验证）
- **存储空间**：设备至少保留 **2.5 GiB** 可用空间
- **前置组件**：已安装 [NickelMenu](https://github.com/pgaskin/NickelMenu)
- **自备 APK**：自行下载纯官方 **微信读书墨水屏版** APK（包名 `com.tencent.weread.eink`，需含 `armeabi-v7a`；推荐 `2.1.2` 及以上纯官方版本，**请勿使用来历不明的修改版**）

---

## 一次性全量安装教程（3 步完成）

### 第 1 步：下载全量包并解压
前往本仓库 [Releases](https://github.com/Intothevoidgithub/VeraDroid_Mini_Kobo_BW/releases) 下载 `VeraDroid-ClaraBW-Mini-v0.2.0-full.zip`，在电脑上解压。

解压后会看到：
- `.adds/`（包含 NickelMenu 入口、完整 Android 7.1.1 底座、优化脚本、15 KB `MiniWifi.apk`、内置透明屏保图）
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
1. 用 USB 连接 Kobo，打开 `KOBOeReader` 盘根目录（macOS 可按 `Cmd + Shift + .` 显示隐藏目录 `.adds`）；
2. 将解压出的 `.adds` 文件夹复制到 `KOBOeReader` 根目录，选择 **「合并 / 替换」**（不会影响已有的 NickelMenu 菜单与其他插件）；
3. 把你下载的纯官方微信读书墨水屏版 APK 重命名为 **`WeRead.apk`**，放进：
   ```text
   KOBOeReader/.adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk
   ```

### 第 3 步：首次启动
1. **安全弹出 USB** 并拔线（如在 Kobo 原系统已连好 Wi-Fi 更佳）；
2. 在 Kobo 主界面打开右下角 **NickelMenu → `Mini - 微信读书`**；
3. 首次启动会自动创建约 2 GiB 的独立 ext4 系统镜像，并自动安装 `MiniWifi.apk` 与 `WeRead.apk`，全程约 2–4 分钟，请保持开盖等待进度条完成进入微信读书。

---

## 日常使用指南

### 1. 手势与控制面板
- **顶部边缘下滑**：极速呼出控制面板（约 0.14 秒），主行直接包含：
  - `反色` / `全刷` / **`wifi设置`** / **`Wi-Fi 开关`**
  - 底部按钮：**`返回 Kobo >`**（也可长按实体电源键约 1.5 秒直接返回 Kobo）
  - 点击「更多设置 +」可调节「方向：竖屏 / 横屏」「透明屏保」「翻页动画」等
- **底部正中上滑**：Android 返回键（退出书页 / 关闭弹窗）
- **合盖 / 短按电源键**：叠加显示透明屏保，3–4 秒后自动冻结 Android 并进入 `mem` 真深度休眠

### 2. 在安卓内选 Wi-Fi & 解决 Kobo Wi-Fi 假死
1. 顶部下滑打开控制面板 → 点 **`wifi设置`**，即可打开极简原生的「Wi-Fi 连接管理」；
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
- 如不想使用透明屏保，在控制面板「更多设置」里关闭「透明屏保」即可回退普通壁纸模式。

### 4. 以后怎么无痛升级官方微信读书？
1. 返回 Kobo 连上 USB，把新版本**纯官方**微信读书墨水屏版 APK 重命名为 `WeRead.apk`，放入 `.adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk`；
2. 弹出 USB 重新进入 `Mini - 微信读书`，系统会自动覆盖安装（**保留登录态与本地书架**）、自动清理安装包并重新应用组件精简；
3. 正常阅读翻页几分钟积累热点后，下次开机或充电时会自动后台触发一次 `speed-profile` 编译恢复丝滑。

---

## 常见问题（FAQ）

- **Q：会修改微信读书 APK 吗？有没有封号风险？**
  - **不会**。本方案全程不解包、不注入、不重签名微信读书 APK，使用的是你自行下载的纯官方安装包。
- **Q：如果某次休眠后难以唤醒怎么排查？**
  - 可查看 `.adds/Veradroid-ClaraBW-Mini/logs/standby.log` 与 `veradroid.log`。如需临时禁用 `mem` 深睡，可在 `.adds/Veradroid-ClaraBW-Mini/` 创建空文件 `DISABLE_MINI_SUSPEND`。
- **Q：想换回原版控制面板怎么办？**
  - 控制面板覆写是非破坏性的，删除 `.adds/Veradroid-ClaraBW-Mini/boot/MiniStub-kobo.apk` 即可立刻还原原版 `MiniStub`。
- **Q：如何彻底卸载？**
  - 返回 Kobo 连接 USB，删除 `.adds/Veradroid-ClaraBW-Mini/` 和 `.adds/nm/veradroid_clara_bw_mini` 即可，不残留任何原系统改动。

---

## 进阶：从源码自行构建（开发者）

本仓库包含全部宿主脚本、`MiniWifi` Java 源码（`android/MiniWifi/`）、显示桥源码（`display/`）和构建脚本（`tools/kobo/`）。如需从上游源码重新装配：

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
