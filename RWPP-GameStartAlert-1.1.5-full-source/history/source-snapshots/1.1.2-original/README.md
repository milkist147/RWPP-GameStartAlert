# RWPP 游戏开始提示器 1.1.2

目标环境：RWML 1.0.5、RWPP Client 2.2.2、Java 17+。

## 本版更新

- 修复 1.1.0 打开客户端设置时的 Compose 崩溃：`AeroTextField` 的 `onFocusChanged` 参数必须为非空函数；本版传入有效的空操作焦点回调。

- 修复自定义 WAV 路径输入框无法输入的问题。RWPP 2.2.2 的 `AeroSettingTextField` 封装将底层 `AeroTextField` 的 `enabled` 固定为 `false`；本版改为直接调用 RWPP 提供的底层可编辑 `AeroTextField`，显式启用输入。
- 输入框使用 Compose `MutableState<String>` 管理文本，输入、粘贴和文件选择后均立即刷新显示，并同步保存到配置。
- 新增“浏览并选择 WAV 文件”按钮，调用 RWPP 官方 `ExtensionFileBridge.openDocument`，由 RWPP 宿主打开桌面文件选择窗口。
- 文件选择完成后检查文件是否存在、可读、扩展名是否为 `.wav`，以及 Java Sound 是否能识别为 WAVE 格式；通过检查后自动填入路径并保存。
- 兼容 Windows 资源管理器“复制为路径”产生的首尾双引号，试听/播放时会自动去除。
- 保留已有提示音下拉框即时刷新、任务栏闪黄、试听、自定义 WAV 播放和 Windows SAPI 语音提示。
- 保留原拓展 ID、配置目录和配置键，1.0.5 至 1.0.9 的已有设置可继续使用。

## 设置位置

**设置 → 客户端 → 游戏开始提示器**

设置项包括：

1. 游戏开始提示音
2. 任务栏闪黄提醒
3. 自定义 WAV 文件路径（可直接输入或粘贴）
4. 浏览并选择 WAV 文件
5. 试听当前提示音

## 技术说明：文本框

RWPP 2.2.2 的 `AeroSettingTextField` 虽然是公开 API，但其内部把 `enabled=false` 传给底层文本框，导致拓展无法通过这个封装启用编辑。本项目中的 `AeroComposeCompat` 通过反射调用 RWPP 公开的 `AeroSciFiThemeKt.AeroTextField-1X8Ix1k` Composable 方法：

- `enabled=true`
- `KeyboardType.Text`，允许字母、数字、斜杠、空格和其他普通文本；提供非空 `onFocusChanged` 回调以兼容 RWPP 2.2.2 Compose 实现
- `VisualTransformation.None`
- 不限制为数字输入
- `MutableState<String>` 驱动即时 UI 更新

该方法因 Compose/Kotlin inline value class 产生 JVM mangled name，Java 源码不能直接通过普通方法调用语法引用，因此使用反射按 2.2.2 API 的公开 JVM 方法名与参数列表调用。没有复制或打包 RWPP 的 Compose 实现。

## 技术说明：文件选择

文件选择通过 `io.github.rwpp.api.ui.core.ExtensionFileBridge.INSTANCE.getOpenDocument()` 调用 RWPP 提供的宿主桥接。官方桌面实现最终转交给 `AppContext.openFileChooser`，使用桌面文件对话框，并通过回调返回 `java.io.File`。

RWPP 2.2.2 的 `ExtensionFileBridge` 没有公开文件扩展名过滤参数，因此文件对话框可能显示其他文件类型。本拓展在回调中校验所选文件，非 WAV 或不可读文件不会覆盖当前保存路径。

## 客户端设置页注册

RWPP Client 2.2.2 的 `SettingsSections` API 可以注册设置区块，但原生客户端页面没有自动遍历第三方注册区块。本扩展使用 RWML `ClassFilePatch` 对 `io.github.rwpp.ui.SettingsScreen` 做窄范围补丁，在原生客户端设置组之后渲染 `rwpp-client` 分类的区块。其他设置页面逻辑保持不变。

该补丁针对 RWPP Client 2.2.2 的目标类和方法签名。其他版本如果改变 `SettingsScreen`，补丁可能跳过。

## 源码结构

- `GameStartAlertExtension.java`：拓展入口、Compose 状态、设置注册、配置读写、事件订阅及 WAV 文件选择。
- `AeroComposeCompat.java`：RWPP 2.2.2 底层 Aero 文本框与按钮的 Java/Compose 互操作桥接。
- `ClientSettingsSectionPatch.java`：向 `rwpp-client` 设置页增加拓展区块渲染。
- `SoundPlayer.java`：提示音播放、WAV 播放和 Windows SAPI 语音。
- `WindowsTaskbarAlert.java`：Windows 任务栏闪烁。
- `META-INF/rwml/class-patches.properties`：声明 `SettingsScreen` 补丁目标。

## 自定义 WAV 路径

可以直接输入绝对路径，例如：

`D:\Audio\GameStart.wav`

也可以点击“浏览并选择 WAV 文件”，从文件资源管理器选择。手动输入时允许粘贴 Windows 资源管理器的“复制为路径”结果，即使带首尾双引号，播放时也会自动移除引号。

建议使用常见未压缩 PCM WAV（例如 16-bit PCM、44.1 kHz 或 48 kHz）。输入或选择后，选择“自定义 WAV 文件”，再通过“试听当前提示音”确认能否播放。

## 编译

使用 JDK 17 或更新版本及 Gradle：

```shell
gradle clean jar
```

依赖位于 `libs/`，通过 `compileOnly` 引用，不会打入拓展 JAR。


## 1.1.2 自定义 WAV 诊断

每次触发试听或游戏开始提示时都会追加诊断记录到游戏工作目录下的 `GameStartAlert-custom-wav-diagnostic.log`。记录包括触发来源、当前选项索引、原始/规范化路径、文件存在性与可读性、WAV 元数据、可用 Java Sound Mixer、Clip 获取/打开/启动/关闭阶段，以及完整失败堆栈。此版本仅增加诊断，不对音频做格式转换。
