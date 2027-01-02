# RWPP 游戏开始提示器 1.2.5

**游戏开始时播放提示音，并可通过 Windows 任务栏闪烁提醒。** 支持内置提示音、Windows SAPI 语音、自定义 OGG，以及多个 OGG 文件随机播放。

- **当前版本：** 1.2.5
- **扩展 ID：** `cn.milkkfc.rwpp.gamestartalert`
- **最低运行环境：** RWML 1.0.5、RWPP 2.3.1、Java 17
- **兼容性：** RWPP 2.3.1 或更新版本（`dependsOn=io.github.rwpp>=2.3.1`）
- **作者：** ChatGPT、milkist
- **许可证：** MIT，详见 [`LICENSE`](LICENSE)

本 GitHub 仓库主要用于托管项目源代码、开发文档和历史资料，供 RWPP 团队审核及其他开发者参考。成品 JAR 将通过 RWPP 官方拓展发布渠道提供；玩家可以在游戏内通过 RWML「拓展管理 → 浏览」查找并安装。

## 功能一览

### 游戏开始提示

收到游戏开始事件时，拓展会根据设置播放提示音。可选声音包括：

- 关闭提示音
- 清脆双音
- 军事通讯音
- 科幻电子音
- 战斗警报音
- 声呐提示音
- Windows SAPI 副官语音
- 单个自定义 OGG 文件
- 多个自定义 OGG（随机播放）

可以单独启用或关闭 Windows 任务栏闪烁提醒。

### 试听提示音

设置页面提供「试听当前提示音」操作，可以在不开始游戏的情况下试听当前选择的声音。试听不会修改已保存的设置。

- 内置提示音：试听当前选中的声音。
- Windows SAPI 语音：拓展会在后台准备 WAV，再交给 RWPP 音频系统播放。
- 单个自定义 OGG：试听已配置的 OGG。
- 随机音库：从音库中随机抽取一条试听；也可以选中某条音频单独试听。

### 浏览并导入 OGG

单个自定义 OGG 模式提供「浏览并使用 OGG 文件」操作；随机音库模式提供「添加 OGG 到随机音库」操作。文件窗口由 RWPP 官方文件选择服务打开，拓展不会自行实现或修改文件对话框。

导入时，拓展会检查文件扩展名、Ogg 容器签名和文件大小，然后把文件复制到拓展自己的数据目录 `sounds`。因此，导入完成后，即使原始 OGG 文件被移动或删除，拓展中已经导入的副本仍可使用。

文件检查规则：

- 文件扩展名为 `.ogg`；
- 文件包含 Ogg 容器签名 `OggS`；
- 文件大小在 64 字节至 32 MiB 之间。

这些检查用于初步排除错误文件，并不等于完整的 Vorbis 解码验证。实际播放时仍由 RWPP 音频系统加载音频。

### 多 OGG 随机音库

将「游戏开始提示音」设为「多个自定义 OGG（随机播放）」，然后重复添加 OGG 文件即可建立音库。

- 音库最多保存 **64 条**音频。
- 游戏开始时，从当前可用的音频中随机选择一条播放。
- 音库中有多条音频时，会尽量避免连续两次选择同一条。
- 可以选中某条音频单独试听，也可以将其从列表移除。
- 从列表移除只会移除音库条目，不会自动删除数据目录中已经导入的文件。

设置页面中的新增或移除操作，需要通过 RWPP 设置页面的保存操作确认；放弃修改则不会保存本次编辑。

## 设置位置与使用方法

设置入口位于：**设置 → 客户端 → 游戏开始提示器**。

1. 在「游戏开始提示音」中选择需要的提示音模式。
2. 使用「浏览并使用 OGG 文件」设置单个自定义声音，或使用「添加 OGG 到随机音库」添加多条声音。
3. 使用「试听当前提示音」检查声音是否符合预期。
4. 根据需要启用或关闭「任务栏闪烁提醒」。
5. 在 RWPP 设置页面保存修改。

## 从 1.2.4 升级

如果 1.2.4 中配置的单个自定义 OGG 路径仍然有效，1.2.5 首次启动时会尝试把该文件复制到拓展数据目录，并将它加入随机音库的第一项。

迁移后仍然保留原来的「单个自定义 OGG 文件」模式，不会自动切换到随机播放。迁移只尝试一次；之后即使用户主动清空音库，也不会在下一次启动时重新导入旧路径。

原有 `soundIndex`、`taskbarFlash` 和历史配置键 `customWavPath` 均继续使用。新增音库数据保存在 `randomOgg.*` 配置项下。

## 安装

1. 退出 Rusted Warfare。
2. 打开游戏目录下的 `extensions` 文件夹。
3. 移除旧版游戏开始提示器 JAR，避免相同扩展 ID 的多个版本同时加载。
4. 将 `RWPP-GameStartAlert-1.2.5.jar` 放入 `extensions` 文件夹。
5. 保留现有 RWML `game-lib.jar` 和 RWPP 文件，不要替换或修改它们。
6. 确认已安装 RWML 1.0.5、RWPP 2.3.1 或更新版本，然后启动游戏。

## 已知现象与验证说明

### 文件选择窗口期间的临时画面异常

部分游戏环境中，打开 RWPP 官方文件选择窗口时，游戏地图可能暂时出现贴图或地形块显示异常；关闭文件选择窗口后，画面恢复正常。用户反馈该现象在 1.1.5 版本中也曾出现。

当前尚未确认这一现象的底层原因。1.2.5 通过 RWPP 官方 `ExtensionFileBridge` 文件选择服务打开系统文件窗口，不自行创建或修改该窗口。此现象不代表拓展会修改地图、地形或游戏贴图文件。

### 本版本的验证范围

1.2.5 已完成 Java 17 目标编译和静态包检查。构建与静态检查不等同于在 Rusted Warfare 的真实游戏进程中运行；文件选择窗口、试听按钮和随机音库的实际使用仍需要在目标游戏环境中测试。

## 官方 API 与实现边界

本拓展通过自身代码调用 RWPP 公开接口：

- `SettingsSections` / `SettingsSection`：将设置注册到 `rwpp-client`，显示在「设置 → 客户端」。
- `AeroSettingDropDown`、`AeroSettingToggle`、`AeroSettingTextField`、`AeroSettingRow`：绘制设置控件。
- `AeroButton`：提供试听和文件操作按钮。由于 Kotlin 值类生成的 JVM 方法名经过名称修饰，Java 侧通过 `MethodHandles` 精确查找并调用公开静态方法，不访问私有成员或内部状态。
- `ExtensionFileBridge.getOpenDocument()` / `getReleaseImportedDocument()`：使用 RWPP 官方文件选择服务，并在导入完成后释放临时文档资源。
- `GameSoundPool` / `GameSound`：加载与播放音频。

本拓展不修改或替换 RWPP、RWML 文件，不使用 Mixin、ASM、ClassFilePatch 或 `SettingsScreen` 补丁，也不把 RWPP、RWML、Kotlin 或 Compose 的宿主实现类打包进拓展 JAR。

## 从源代码构建

### 构建环境

- JDK 17 或更新版本；
- RWML 1.0.5 的映射版 `game-lib.jar`；
- RWPP 2.3.1 或更新版本的统一拓展 JAR。

外部依赖不随源码包分发。请从自己合法取得的游戏 / RWML / RWPP 安装文件或官方开发资料中准备对应 JAR。单独的 `io.github.rwpp.api` transition JAR 不需要作为本项目的编译依赖。

可以把依赖放在以下默认位置：

```text
libs/
├── RWML1.0.5game-lib.jar
└── RWPP-2.3.1.jar
```

也可以在构建命令中传入两个依赖 JAR 的完整路径。

### Windows

在项目根目录打开终端或命令提示符，执行：

```bat
build.bat "路径\RWML1.0.5game-lib.jar" "路径\RWPP-2.3.1.jar"
```

### Linux / macOS

在项目根目录执行：

```sh
./build.sh "/path/to/RWML1.0.5game-lib.jar" "/path/to/RWPP-2.3.1.jar"
```

构建成功后，成品位于：

```text
dist/RWPP-GameStartAlert-1.2.5.jar
```

RWML 和 RWPP JAR 只作为编译依赖，不会被打包进游戏开始提示器。

## 项目结构

```text
.
├── src/main/java/                 # 拓展 Java 源代码
├── src/main/resources/            # 拓展描述文件等资源
├── tools/                         # 验证工具
├── history/                       # 历史版本资料
├── libs/                          # 本地编译依赖（不随项目分发）
├── build/                         # 编译中间文件（自动生成）
├── dist/                          # 构建生成的 JAR
├── build.bat                      # Windows 构建脚本
├── build.sh                       # Linux / macOS 构建脚本
├── CHANGELOG.md                   # 版本更新记录
└── BUILD-VERIFICATION.md          # 构建与验证记录
```

## 更新记录与历史版本

- 详细更新记录见 [`CHANGELOG.md`](CHANGELOG.md)。
- 历史版本的保存情况见 [`history/HISTORY-INDEX.md`](history/HISTORY-INDEX.md)。
- 成品 JAR 的正式发布状态和玩家下载方式，以 RWPP 官方拓展列表及游戏内 RWML「拓展管理 → 浏览」显示的信息为准。

历史版本资料用于追溯开发过程；当前维护和重新构建应以仓库根目录中的 1.2.5 源代码为准。
