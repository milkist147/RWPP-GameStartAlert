# RWPP 游戏开始提示器 1.2.4

目标运行环境：**RWML 1.0.5 + RWPP 2.3.1 或更新版本 + Java 17**。

本版以 RWPP 2.3.1 为基准，使用公开 `SettingsSections` API 将完整设置区块注册到 **设置 → 客户端（rwpp-client）**。RWPP 2.3.1 的设置页面会按当前分类渲染匹配的第三方 `SettingsSection`，不需要修改 RWPP 页面。

## 1.2.4 修复

修复自定义 OGG 路径输入框无法输入的问题。此前拓展调用 RWPP 官方 `AeroSettingTextField` 时，将第七个参数 `lengthLimitCount` 错误地传为 `0`。该参数表示允许输入的最大字符数，值为 `0` 会拒绝任何非空文本。

本版将该参数改为 `Integer.MAX_VALUE`，也就是不对路径长度施加实际限制。`enabled = true`、Compose `MutableState` 草稿同步及其他设置逻辑保持不变。**这只是拓展自身的一处参数修正，不需要修改或替换 RWPP / RWML。**

没有使用 Mixin、ASM、ClassFilePatch、`SettingsScreen` 补丁或反射调用 Compose 内部方法。

## 拓展介绍

在游戏开始时触发Windows任务栏图标闪烁提示，并播放一段提示音。提示音可以自定义

作者：**ChatGPT、milkist**

## 功能

1. 提示音：关闭、清脆双音、军事通讯音、科幻电子音、战斗警报音、声呐提示音、Windows SAPI 副官语音、自定义 OGG。
2. 游戏开始时闪烁 Windows 任务栏按钮，可在设置中关闭。
3. 自定义 OGG：输入绝对路径或相对于游戏目录的路径。
4. 设置页面使用 RWPP 的保存 / 放弃修改流程。
5. 内置提示音通过 RWPP `GameSoundPool` 播放；Windows SAPI 语音先生成 WAV，再交给 RWPP 音频系统播放。
6. 自定义 OGG 使用文件内容 SHA-256 作为缓存键；替换文件后不会误用旧缓存。
7. 音频诊断写入游戏目录下的 `GameStartAlert-custom-ogg-diagnostic.log`；任务栏诊断写入 `GameStartAlert-debug.txt`。

## 设置位置

启动游戏后进入：

**设置 → 客户端 → 游戏开始提示器**

页面提供游戏开始提示音、任务栏闪烁开关和自定义 OGG 文件路径输入框。路径框使用 RWPP 官方 Aero 设置文本框，可以直接编辑。修改后使用 RWPP 设置页面的保存 / 放弃修改功能。

当前版本暂不包含文件浏览按钮和试听按钮；自定义 OGG 可通过实际游戏开始事件验证。

## 配置兼容

设置保存在拓展数据目录的 `settings.properties` 中，沿用旧版配置键：

- `soundIndex`
- `taskbarFlash`
- `customWavPath`（历史键名保留；当前保存的是 OGG 路径）

因此，之前版本保存的声音选项、任务栏开关和自定义 OGG 路径会继续读取。切换版本时不要同时加载多个游戏开始提示器 JAR，因为它们使用相同拓展 ID。

## 安装

1. 退出游戏。
2. 从 `extensions` 目录移除旧版游戏开始提示器 JAR。
3. 将 `RWPP-GameStartAlert-1.2.4.jar` 放入游戏的 `extensions` 目录。
4. 不要替换或修改 RWML 的 `game-lib.jar`。
5. 确认已安装 RWPP 2.3.1 或更新版本，再启动游戏。

## 使用自定义 OGG

在「设置 → 客户端 → 游戏开始提示器」中，将“游戏开始提示音”设为“自定义 OGG 文件”，并在路径框中输入：

- 绝对路径，例如 `G:\Games\Rusted Warfare\alert.ogg`；或
- 相对于游戏目录的路径，例如 `sounds\alert.ogg`。

文件必须是可读取的 OGG/Vorbis 文件，大小不超过 32 MiB。

## 构建源码

需要 JDK 17 或更新版本。编译时使用 RWML 1.0.5 的映射 `game-lib.jar` 和 RWPP 2.3.1 统一拓展 JAR。将它们分别放在 `libs/RWML1.0.5game-lib.jar`、`libs/RWPP-2.3.1.jar`，或将两个文件的完整路径作为构建脚本参数传入。

Windows：

```bat
build.bat "路径\RWML1.0.5game-lib.jar" "路径\extension-io.github.rwpp-2.3.1.jar"
```

Linux/macOS：

```sh
./build.sh "/path/to/RWML1.0.5game-lib.jar" "/path/to/extension-io.github.rwpp-2.3.1.jar"
```

构建结果位于 `dist/RWPP-GameStartAlert-1.2.4.jar`。外部依赖只用于编译，不会打入拓展 JAR。单独的 `io.github.rwpp.api` transition JAR 不需要作为编译依赖。

## 验证边界

本次使用用户提供的 RWML 1.0.5 `game-lib` 和 RWPP 2.3.1 主拓展 JAR 作为只读编译依赖，并以 `javac --release 17` 编译拓展自身源码。静态验证会检查版本依赖、客户端设置分类、Compose 状态绑定、文本框 `enabled` 和 `lengthLimitCount` 参数，以及 JAR 不包含 RWPP/RWML 类或页面补丁。

本次在构建环境中完成了编译和静态包检查，但没有在用户的真实游戏进程中运行图形界面。仍需在游戏里实测：文本框能否正常输入和移动光标、保存 / 放弃修改、游戏开始提示音和 Windows 任务栏闪烁。
