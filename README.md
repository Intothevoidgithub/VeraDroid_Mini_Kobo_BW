# VeraDroid Mini for Kobo Clara BW

将 VeraDroid Mini 移植到 **Kobo Clara BW（N365）**，用于运行微信读书墨水屏版。Android 7.1.1 在 Kobo 原厂内核上从独立的 ext4 镜像启动。通过 NickelMenu 进入阅读，退出后回到 Kobo 原生界面。

这是实验性移植。当前版本限定 **N365、设备代码 `391`、固件 `4.46.23836`**。已在一台设备上验证 Android 启动、微信读书 2.1.2 安装与阅读，以及返回 Kobo。Mini 比完整版更流畅，打开书籍和加载页面时仍可能有停顿。

## 准备

- 一台 **Kobo Clara BW N365**，已安装 [NickelMenu](https://github.com/pgaskin/NickelMenu)，设备至少有 **2.5 GiB** 可用空间。
- 一份自行取得的 **微信读书墨水屏版 2.1.2** 独立 APK（版本号 `10245900`，包名 `com.tencent.weread.eink`，含 `armeabi-v7a`）。其他版本尚待验证。
- 一台可运行 Python 3.9 或更新版本、Git、Zig **0.13.0** 和支持 SquashFS 的 7-Zip 命令行工具 `7zz` 的电脑。开发构建在 macOS 上验证。

## 在电脑上生成安装目录

此目录可以独立构建 Clara BW Mini，无需另行克隆 Veradroid-Libra2 源码。构建时使用已发布的 Kobo 宿主工具包和 VeraDroid Mini PW6 用户态。构建器会校验这两份输入，并在本地生成安装目录。

1. 将 [Veradroid-Libra2-1.3.3-full.zip](https://github.com/scokyfei/Veradroid-Libra2/releases/download/v1.3.3/Veradroid-Libra2-1.3.3-full.zip) 和 [VeraDroid Mini 0.4.50 的 PW6 离线包](https://veradroid.wenjin.jp/bundles/veradroid-mini-pw6-0.1.0.tar.gz?v=f8651cf2) 放到任意目录，保持下载的压缩包原样。Libra 2 文件用于提供宿主工具。PW6 文件用于提供 Mini 的 Android 用户态。
2. 核对两个文件的 SHA-256。Mini 的文件名沿用 `0.1.0`，实际构建为 `0.4.50`。上游可能用同名文件更新版本。

   | 文件 | SHA-256 |
   | --- | --- |
   | `Veradroid-Libra2-1.3.3-full.zip` | `d381d7e1ebcae9fc1858b3dea905c46c564eeae5e91a0890b26c826a4edbdd96` |
   | `veradroid-mini-pw6-0.1.0.tar.gz` | `f8651cf299e0f45a3df9217b27df3127919e337ce00ee222c6e5a58174b39341` |

3. 在本仓库根目录运行以下命令。将 `INPUTS` 指向上一步的下载目录，并把自己取得的 APK 放在那里，命名为 `WeRead.apk`。构建器保留 APK 原始签名，并在 DEX 校验匹配时启用上游的 ART 热点配置。

   ```sh
   INPUTS="/path/to/downloads"
   git clone https://github.com/NiLuJe/FBInk.git build/fbink
   git -C build/fbink checkout bab62e96716ef978dab52048eb4d1c79a8eecfa7
   git -C build/fbink submodule update --init --recursive
   FBINK_DIR="$PWD/build/fbink" sh tools/kobo/build-clara-bw-epd.sh
   python3 tools/kobo/make-clara-bw-mini.py \
     "$INPUTS/Veradroid-Libra2-1.3.3-full.zip" \
     "$INPUTS/veradroid-mini-pw6-0.1.0.tar.gz" build/clara-bw-mini \
     --epd build/clara-bw-host/veradroid-epd \
     --weread-apk "$INPUTS/WeRead.apk"
   ```

   构建目标应为一个尚未存在的目录。也可以省略 `--weread-apk`，随后手动创建 `.adds/Veradroid-ClaraBW-Mini/apps/` 并放入 `WeRead.apk`，这种方式会跳过构建时的热点配置匹配。

## 安装和使用

1. 在 Kobo 原生界面先连好 Wi-Fi，再用 USB 连接电脑。
2. 把 `build/clara-bw-mini/.adds/` 下的两个条目按原路径合并到 Kobo 卷的 `.adds/`，保留已有的 NickelMenu 配置。macOS 或 Linux 可以执行下列命令，把卷路径换成实际路径。

   ```sh
   KOBO_VOLUME=/Volumes/KOBOeReader
   cp -R build/clara-bw-mini/.adds/. "$KOBO_VOLUME/.adds/"
   ```

3. 安全弹出并拔线，从 NickelMenu 选择 **Mini - 微信读书**。首次启动会创建约 **2 GiB** 的系统镜像并安装 APK。建盘、应用安装和首次打开可能需要数分钟，请等进度画面结束。
4. Mini 采用单应用模式，进入后直接打开微信读书。从屏幕**最上沿向下滑**可呼出上游 MiniPanel。面板保留「返回 Kindle」的原文，该操作在 Clara BW 上返回 Kobo。也可以长按实体电源键约 **1.5 秒**返回 Kobo。

Mini 共享 Kobo 原生 Wi-Fi。建议回到 Kobo 后再连接 USB。保护套合盖和开盖使用轻量屏保流程，内核深度挂起保持关闭。真机日志已记录 MiniPanel 启动和返回 Kobo。磁吸保护套的开合仍待真机确认。

## 卸载和反馈

- 退出 Mini 后连接 USB。备份 `.adds/Veradroid-ClaraBW-Mini/` 后，删除该目录和 `.adds/nm/veradroid_clara_bw_mini`。Mini 的登录状态、设置和本地下载保存在对应的系统镜像中。
- 反馈时请附上机型、固件号、APK 版本和复现步骤。相关日志在 `.adds/Veradroid-ClaraBW-Mini/logs/`。分享前请删除日志里的设备编号、网络信息和账户内容。

## 上游和许可

- **VeraDroid / VeraDroid Mini** 由 ajie（xyc0677）开发。移植保留上游 **VeraDroid** 启动画面及 MiniPanel。 [VeraDroid 源码](https://github.com/xyc0677/veradroid) · [VeraDroid Mini](https://veradroid.wenjin.jp/mini)
- **Kobo 宿主移植**基于 scokyfei 的 Veradroid-Libra2，源码基线 `5889f38`。本项目保留运行 Mini 所需的宿主脚本和显示桥源码，构建器从其 `v1.3.3` 二进制发行包提取宿主工具。 [Veradroid-Libra2 源码](https://github.com/scokyfei/Veradroid-Libra2/tree/5889f38) · [v1.3.3 发行版](https://github.com/scokyfei/Veradroid-Libra2/releases/tag/v1.3.3)
- 显示、设备适配和入口参考 FBInk、KOReader 和 NickelMenu。 [FBInk](https://github.com/NiLuJe/FBInk) · [KOReader](https://github.com/koreader/koreader) · [NickelMenu](https://github.com/pgaskin/NickelMenu)
- 本仓库的移植代码沿用 **GPL-3.0-or-later**。各组件适用各自的许可。GitHub 发布内容为源码和构建工具，Android 镜像、预编译上游工具和微信读书 APK 由用户在本地提供。 [LICENSE](LICENSE) · [NOTICE](NOTICE) · [THIRD_PARTY.md](THIRD_PARTY.md)
