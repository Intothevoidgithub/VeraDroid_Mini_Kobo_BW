# Changelog

## v0.3.0 (2026-12-16)

### 新增功能
- **全新极简独立控制面板（`QuickPanel.apk`，17 KB，v1.4）**：取代厚重的旧版面板，单 View 零动画绘制，集成：
  - 顶栏 24 小时制实时时钟（`HH:mm`）与电量图标；
  - 亮度 / 暖光直连滑动条（仅写对应背光 sysfs，不触发多余状态重算）；
  - 底部四键栏：**`Wi-Fi 已连/未连/切换中/关`（已连时下方附显示当前 SSID）** ｜ **`Wi-Fi 设置`**（拉起 `MiniWifi`） ｜ **`反色 开/关`**（系统级夜间反色，直接向 `veradroid-epd` 发送 `SET` + `FULL` 清残影并持久化） ｜ **`返回 Kobo`**。
- **右上角常驻电量角标（`BatteryHud`）**：内嵌于 `QuickPanel.apk`，白底黑字极简显示百分比与电池图标（充电显示 `+`），完全触摸穿透（不挡微信读书点击）、零轮询（仅监听系统电量广播，百分比变化才重绘）、打开控制面板时自动隐藏避让关闭按钮；如需关闭可在根目录创建空文件 `DISABLE_BATTERY_HUD`。
- **系统级 24 小时制时间同步**：在 Clara BW Mini 启动路径接入 `time_format_apply` 并默认 `TIME_12_24=24`，使 Android 系统与微信读书自动采用 24 小时制。
- **划线评论 Emoji 与符号字库补全**：内置静态黑白矢量字体 `NotoEmoji-Regular.ttf`（1512 个 emoji）与 `NotoSansSymbols2-Regular.ttf`（2955 个符号），容器启动时自动安装至 `/system/fonts/` 对应原版 `fonts.xml` 回退项，解决精简镜像评论区 emoji / 符号显示为方块（`□`）的问题，且不干扰微读阅读字体列表。

### 修复
- **彻底修复合盖待机“假唤醒”死循环**：修复 `boot/lib/sleep.sh` 中 `mini_deep_suspend()` 在 `/sys/power/state` 瞬态失败时误把触控时间戳或中断抖动当作用户唤醒、导致合盖状态下反复点亮前光与重连 Wi-Fi 的问题；追踪并清理唤醒后台 Wi-Fi 恢复进程（`sleep.wifi.pid`），防止快速开盖/合盖竞态；失败时保持 0% 前光冻结屏保并在 60s 后重试。实测连续待机 **13 小时 48 分钟仅掉电 1%**。
- **精准硬件空闲计时与防误休眠**：引入基于 `CLOCK_BOOTTIME` 硬件触控状态的 `mini_input_age` 空闲计时器，后台时钟刷新或同步不再重置 15 分钟息屏计时，手指按住屏幕时不误息屏。

### 性能优化与显示调优
- **宿主后台极致精简**：启用 `QuickPanel` 时，`veradroid.sh` 与 `stop.sh` 跳过加载 7 个闲置旧模块（蓝牙、USB MTP、旧状态汇总、电量图表、屏保选择器、锁屏、网页管理），不再挂载 `MiniStub-kobo.apk` 与 BlueALSA HAL；看门狗清醒唤醒周期由 10s 放宽至 30s（减少 67% 唤醒），阅读期间延后非必要后台扫描。
- **墨色均匀度调优**：调整微信读书显示预设 `appprofiles-clara-bw.conf` 为 `KFB_CONTRAST=1.25; KFB_FLASH=6; KFB_SETTLE=25`（兼顾文字笔画均匀深黑、定期全刷抑制微胶囊电荷漂移与翻页/划线合帧）。
- **Binder 原生拉起微读**：`mini_open_weread()` 优先走原生 Binder 事务避免额外 JVM 进程；默认关闭开机自动重编译以保留已有 ART 产物（仍支持手动创建 `COMPILE_WEREAD_ONCE` 触发）。

## v0.2.0 (2026-12-13)

### 新增功能
- **极简原生 Wi-Fi 管理工具（`MiniWifi.apk`，15 KB）**：支持在安卓内直接扫描附近热点、查看信号强度（纯 ASCII `#`/`-` 无缺字）、一键连接已保存网络、调用 `VeraIME` 输密码连接新网络（含中文 SSID 与手动添加隐藏网络）、长按忘记网络、以及一键「重置芯片」。零后台常驻，退出即释放内存。
- **控制面板 Kobo 定制覆写（`boot/MiniStub-kobo.apk`）**：非破坏性 `mount --bind` 挂载，将「返回 Kindle」改为「返回 Kobo >」，把原先无效的「封面屏保」按钮改为「wifi设置」并移至主行 Wi-Fi 开关旁，将「方向」移至「更多设置」。
- **内置透明 PNG 屏保示例**（`screensaver/custom_transparent.png`）与一键转换脚本 `tools/install/make-transparent-saver.py`。
- **一键安装脚本**（`install-macos.sh` / `install-windows.ps1`）与一次性全量 Release 安装包。

### 修复
- **放宽 Clara BW 固件号硬限制**：注释掉 `boot/lib/kobo.sh` 中对 `4.46.23836` 的精确版本号写死限制，改为直接校验 `4.9.77` 内核与 `hwtcon`/`binder`/`vndbinder`/`ashmem`/`uinput` 运行能力，避免 `N365` 其他固件版本误报「内核模块加载失败」。
- **彻底修复 Clara BW MTK Wi-Fi 唤醒断网 & 假死问题**：在 `boot/lib/kobo.sh` 中补齐 `/proc/driver/wmt_dbg` LPBK 复位时序，改为先等 `wlan0` 就绪并确认 `wpa_cli ping` → 主动扫频并等 `wpa_state=COMPLETED` → 再执行 `dhcpcd`，失败自动重置重试一次。
- **彻底修复待机高耗电问题**：修复 `boot/lib/sleep.sh` 的 `sleep_transfer_busy()` 误判残留编译锁目录导致无法冻结 Android 与 `mem` 挂起的问题，增强 `mini_deep_suspend()` 重试与误唤醒重睡逻辑。
- **彻底修复 Clara BW 透明屏保不显示**：改用 `fbink-img -q -b` 写入 `/dev/fb0` + 新版 `bin/fbink -q -w -s -W GC16` 触发 MTK `hwtcon` 刷新并等待完成；补齐控制面板 `savertrans` 持久化处理。

### 性能优化
- **控制面板极速拉起**：`mini_panel_open()` 与 `mini_wifi_open()` 改用原生 C++ `/system/bin/service call activity 3` Binder 快路径（5.2s → ~0.14s）。
- **墨水屏深度去手机化**：离线清理手机向动画/传感器/Daydream/GPS/验证器配置；新增 `veradroid_eink_unavailable_features.xml`；屏蔽腾讯远程配置域名（不动微信读书业务域名）。
- **单核 1 GHz / 448 MB 内存专项调优**：调优 MT8113T `policy0/interactive` 升频策略、`KFB_HZ=30`、后台进程上限 `4`（保留 `:seg` 热驻留）、`MiniStub` OOM 保护、系统 UI 一次性 `speed` AOT、以及升级纯官方微信读书 APK 后的自动 `speed-profile` 后台重编译。

## v0.1.0 (2026-12-08)
- Initial experimental port of VeraDroid Mini for Kobo Clara BW (N365).
