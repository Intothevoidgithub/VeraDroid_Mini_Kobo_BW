# Changelog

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
