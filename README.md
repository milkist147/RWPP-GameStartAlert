# RWPP 游戏开始提示器（GameStartAlert）

**当前版本：1.1.5**  
**扩展 ID：** `cn.milkkfc.rwpp.gamestartalert`  
**最低 RWML 版本：** `1.0.5`  
**Java 版本：** `17`  
**主要用途：** 在多人游戏开始时播放提示音，并提供 Windows 任务栏提醒。

GameStartAlert 是一个面向 Rusted Warfare / RWPP 的客户端扩展。当前版本支持自定义 OGG Vorbis 提示音，并使用游戏自带的 OGG 解码器将音频解码为 PCM 后播放。

## 功能

- 在检测到游戏开始事件时播放提示音。
- 支持内置提示音、Windows 语音提示及自定义 OGG Vorbis 音频。
- 支持在客户端设置中选择自定义音频文件并试听。
- 支持 Windows 任务栏提醒。
- 输出音频诊断日志，记录文件检查、OGG 解码、PCM 格式、Clip 启动/结束事件及异常信息。
- 自定义 OGG 播放使用游戏原生 `OggInputStream`，先解码为 PCM，再交给 Java Sound `Clip`。

## 当前版本的修复

### 1.1.5

- 修复 `Clip.start()` 返回后立即检查 `isRunning()`，可能因异步启动尚未完成而误判播放结束的问题。
- 使用 Java Sound `LineEvent` 等待实际的 START 和 STOP 事件。
- 播放结束后检查播放帧位置，避免音频尚未播放完整就报告成功。
- 保留 1.1.4 中使用游戏原生 OGG/Vorbis 解码器并转换为 PCM 的播放流程。

### 1.1.4

- 使用游戏原生 `OggInputStream` 解码 OGG/Vorbis 音频。
- 将解码后的 16-bit little-endian PCM 数据交给 Java Sound `Clip` 播放。

### 1.1.3

- 自定义提示音由 WAV 文件改为 OGG/Vorbis 文件。
- 增加自定义 OGG 文件诊断日志。

## 安装

从 RWPP 扩展发布页面下载与游戏版本兼容的 `RWPP-GameStartAlert-1.1.5-OGG.jar`，按 RWPP 的扩展安装方式放入游戏的扩展目录。

升级时先移除旧版 GameStartAlert，再安装新版，避免同一个扩展 ID 被重复加载。自定义提示音文件应为 OGG Vorbis 格式。

## 源码目录

```text
.
├── README.md
├── CHANGELOG.md
├── BUILD-VERIFICATION.md
├── build.bat
├── build-full-source.bat
├── test-playback-wait.bat
├── base/
│   └── RWPP-GameStartAlert-1.1.4-OGG.jar
├── src/
│   └── main/
│       ├── java/cn/milkkfc/rwpp/gamestartalert/
│       └── resources/META-INF/
├── tools/
└── history/
    ├── source-snapshots/
    ├── patches/
    └── release-jars/
```

`src/main/java` 和 `src/main/resources` 是当前 1.1.5 的主源码及资源。`tools` 保存构建补丁工具和测试程序。`base` 保存用于增量构建的 1.1.4 扩展 JAR；这是本项目的构建基础文件，不是 RWPP 或 Rusted Warfare 的大型外部依赖。

`history` 仅用于保存历史资料，不参与当前 1.1.5 的常规编译。

## 构建环境和外部依赖

构建当前版本需要：

- Windows 环境（仓库提供 `.bat` 构建脚本）。
- JDK 17 或更高版本，能够运行 `javac`、`java` 和 `jar`。
- 与目标游戏/RWPP 版本匹配的 RWML/RWPP `game-lib.jar`。
- 如果要从全部 Java 源文件直接重建 JAR，还需要对应版本的 RWPP API / Extension API JAR。

**外部依赖不包含在本仓库中。** 请从自己合法取得的游戏/RWPP 安装文件或官方开发资料中准备这些 JAR，并确认其版本与目标环境匹配。本项目不要求修改或替换用户游戏目录中的 `game-lib.jar`。

注意不要删除 `base/RWPP-GameStartAlert-1.1.4-OGG.jar`：它是仓库内 `build.bat` 所需的 1.1.4 项目基础 JAR，与需要在本机另外准备的游戏库不同。

### 方法 A：构建正式发布 JAR（增量构建）

此方式以仓库内的 1.1.4 项目基础 JAR 为起点，编译 1.1.5 的播放实现和补丁工具，再生成 1.1.5 安装 JAR。它需要本机的 `game-lib.jar`：

```bat
build.bat "G:\路径\到\game-lib.jar"
```

生成文件：

```text
dist\RWPP-GameStartAlert-1.1.5-OGG.jar
```

### 方法 B：从当前完整 Java 源码构建

此方式直接编译 `src/main/java` 中的全部当前 Java 源文件，并复制 `src/main/resources` 中的资源。它需要本机的 `game-lib.jar` 和 RWPP API JAR：

```bat
build-full-source.bat "G:\路径\到\game-lib.jar" "G:\路径\到\RWPP-API.jar"
```

生成文件：

```text
dist-full-source\RWPP-GameStartAlert-1.1.5-full-source-build.jar
```

两种构建方式的目标不同：方法 A 是当前正式发布 JAR 的增量构建路径；方法 B 用于直接编译当前完整 Java 源码。构建所需的外部 JAR 应保留在本机，不必上传到公开仓库。

## 历史源码和版本档案

`history/source-snapshots` 保存可取得的旧版本源码快照；`history/patches` 保存部分版本的增量改造源码；`history/release-jars` 保存可取得的旧版发布 JAR。详细保存情况请查看 [`history/HISTORY-INDEX.md`](history/HISTORY-INDEX.md)。

历史资料的来源和完整程度并不完全相同：

- 1.0.5 至 1.0.8：保存有原始源码工程快照。原工程中的大型外部依赖 JAR 未重复放入历史目录。
- 1.0.9：保存有部分原始 Java 源文件。
- 1.1.0 至 1.1.1：目前保存的是发布 JAR，未取得完整独立源码包。
- 1.1.2：仓库中分别保留可取得的原始源码包内容（若存在于 `1.1.2-original`）和恢复整理材料（`1.1.2-recovered`）。两者应按各自目录中的说明区分，不应把恢复整理材料误称为当时的原始源码。
- 1.1.3 至 1.1.4：保存有 OGG 改造、Vorbis 解码及 PCM 播放的增量补丁源码。
- 1.1.5：当前主源码版本。

由于早期开发资料的保存情况不同，本仓库不会把无法取得的版本源码伪装成原始源码。请以各历史目录内的来源说明为准。

## 验证说明

1.1.5 的源码编译、OGG 解码样本测试和 Clip 异步事件等待回归测试记录见 [`BUILD-VERIFICATION.md`](BUILD-VERIFICATION.md)。这些测试不等同于在所有 Windows 音频设备上的兼容性测试；实际使用时仍应在目标游戏环境中试听。

## 更新记录

完整更新记录见 [`CHANGELOG.md`](CHANGELOG.md)。

## 作者与贡献

扩展元数据中记录的作者：ChatGPT、milkist。

欢迎提交问题报告和改进建议。提交问题时，请尽量附上 GameStartAlert 版本、RWML/RWPP 版本，以及诊断日志中与本次播放尝试有关的部分。

## 许可证

本仓库应以根目录中的 `LICENSE` 文件所声明的许可证为准。若仓库尚未添加 `LICENSE`，则不要推断本项目已经采用 MIT 或其他开源许可证；在确定作者希望授予的使用、修改和再分发权限后，再添加对应许可证文件。
