# S-Music

<p>
  <strong>个人 Android 音乐播放器（v4.0-beta）</strong><br />
  基于开源项目 <a href="https://github.com/XiaoZhi0729/Sonify">Sonify</a>（GPL-3.0）重构：Jetpack Compose + Glasmio 液态玻璃引擎 + Media3 播放内核，
  并接入落雪音乐（LX Music）自定义音源与多平台直连解析引擎（QQ / 网易云 / 酷狗 / 酷我）。
</p>

## 主要特性

- **液态玻璃 UI**：Sonify 同款玻璃材质底栏 / 迷你播放器 / 播放页，支持手机与平板。
- **多音源在线解析**：
  - 内置两个 LX 音源脚本：`fish_music` 与「轻量音源（四平台多线路）」；
  - 支持在「设置 → 音源管理」中通过链接或粘贴脚本导入其它 LX 音源，随时切换 / 删除 / 查看日志；
  - 解析顺序：原平台直连 → 自动切换其它已启用音源 → 跨平台同名匹配（自动匹配同名同歌手的可用音源）。
- **跨平台匹配提示**：发生跨平台匹配或自动换源时弹出提示，并把当前播放条目的歌名、歌手、封面与平台小标替换为实际匹配到的歌曲。
- **平台小标**：搜索结果 / 歌单 / 资料库歌曲行显示 QQ / 网易 / 酷狗 / 酷我 / 咪咕 平台标签。
- **播放记忆**：退出应用后再次进入自动恢复上次播放的歌曲、播放队列与进度（不自动出声）。
- **歌单自定义封面**：在歌单列表长按歌单，或在歌单详情页右上角菜单中「设置歌单封面 / 移除歌单封面」。
- **歌词当前句居中**：放大加粗的当前句固定在歌词区垂直中央显示。
- **运行日志**：普通运行日志写入 `filesDir/diagnostics/app.log`，并接入 Sonify 诊断日志导出（设置 → 关于/诊断）。
- 保留 Sonify 原有本地资料库、播放队列、音效、USB 独占、通知栏/车机歌词等能力。

## 构建

环境要求：JDK 17、Android SDK（platform 37 / build-tools 37.0.0，CMake 3.22.1）。

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

- 包名：`com.smusic.app`（debug 版为 `com.smusic.app.debug`）
- 签名：`keystore/smusic-release.jks`（已配置在 `app/build.gradle` 的 release signingConfig 中）

## 版本

- `v4.0-beta`（versionCode 18）：以 Sonify 为基座重构，接入 LX 多音源 / 跨平台匹配 / 平台标 / 歌单封面 / 歌词居中 / 播放记忆 / 运行日志。

## 致谢与许可

- 基座：[Sonify](https://github.com/XiaoZhi0729/Sonify)（GPL-3.0），其致谢 MD3 Music、Flamingo 等项目。
- 自定义音源协议：[lx-music-desktop](https://github.com/lyswhut/lx-music-desktop)（LX Music）。
- 本项目遵循 GPL-3.0 许可，详见 [LICENSE](LICENSE)。
