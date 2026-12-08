# 上游组件与许可

Clara BW Mini 移植代码沿用 GPL-3.0-or-later。原版权与第三方声明保留在 [NOTICE](NOTICE)，许可正文见 [LICENSE](LICENSE)。

| 组件 | 此项目中的用途和来源 |
| --- | --- |
| VeraDroid / VeraDroid Mini，ajie（xyc0677） | Mini 的 Android 用户态、启动页和 MiniPanel 在本地从上游 **0.4.50 PW6** 离线包取得。上游 Android 用户态基于 AOSP，具体许可由对应组件及原发行包各自规定。 [VeraDroid 源码](https://github.com/xyc0677/veradroid) · [VeraDroid Mini](https://veradroid.wenjin.jp/mini) |
| Veradroid-Libra2，scokyfei | 本仓库的 Kobo 宿主脚本和显示桥基于 `5889f38`，沿用 GPL-3.0-or-later。构建器在本地从 **v1.3.3** 发行包取出宿主工具、字体及初始化配置。组件对应源码、许可和构建说明见原项目。 [源码和第三方声明](https://github.com/scokyfei/Veradroid-Libra2/blob/5889f38/THIRD_PARTY.md) · [v1.3.3 发行版](https://github.com/scokyfei/Veradroid-Libra2/releases/tag/v1.3.3) |
| FBInk，NiLuJe | 显示桥链接 FBInk 的 `bab62e96716ef978dab52048eb4d1c79a8eecfa7`，由 `tools/kobo/build-clara-bw-epd.sh` 编译，遵循 GPL-3.0-or-later。 [FBInk 对应源码](https://github.com/NiLuJe/FBInk/tree/bab62e96716ef978dab52048eb4d1c79a8eecfa7) |
| NickelMenu 和 KOReader | 设备入口依赖用户自行安装的 NickelMenu。触摸适配参考 KOReader 的设备配置。 [NickelMenu](https://github.com/pgaskin/NickelMenu) · [KOReader](https://github.com/koreader/koreader) |

本项目以源码形式发布。上游二进制包由使用者自行下载和校验，微信读书 APK 由使用者自行取得。构建输入的版本和 SHA-256 见 [README](README.md)。
