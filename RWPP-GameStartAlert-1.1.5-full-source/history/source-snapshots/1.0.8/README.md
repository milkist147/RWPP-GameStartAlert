# RWPP 游戏开始提示器 1.0.8

目标环境：RWML 1.0.5、RWPP Client 2.2.2、Java 17+。

## 本版修改

- 将游戏开始提示音下拉框、任务栏闪黄提醒、自定义 WAV 文件路径和试听动作统一放入 **设置 → 客户端**。
- 修复客户端设置页面崩溃：所有 AeroSetting 控件显式传入 `Modifier.Companion`，不再向非空 Modifier 参数传入 `null`。
- 修复“游戏开始提示音”下拉框不可交互：将 `AeroSettingDropDown` 的 `enabled` 参数设为 `true`（此前误传 `false`，导致控件显示为灰色）。
- 删除原先 `拓展 → 游戏开始提示器` 页面中的设置项注册，避免同一设置重复出现。
- 设置值仍保存在扩展数据目录中的 `settings.properties`，沿用 1.0.5 的配置键，原有配置会继续生效。
- 保留 StartGameEvent 触发方式、提示音合成/自定义 WAV/Windows SAPI 和 Windows 任务栏闪烁逻辑。

## 为什么需要界面补丁

RWPP Client 2.2.2 的 `SettingsSections` API 可以注册设置区块，但 `SettingsScreen` 目前只会在 `graphics` 分类中渲染这些注册区块。原生客户端分类 `rwpp-client` 则直接绘制 RWPP 自带的设置组，没有遍历第三方注册区块。

本扩展因此使用 RWML 的 `ClassFilePatch` 对 `io.github.rwpp.ui.SettingsScreen` 做窄范围补丁：在原生 `rwpp-client` 设置组之后，按 RWPP 原生 graphics 区块的相同方式，渲染类别为 `rwpp-client` 的注册区块。其余页面分支与 RWPP 的设置逻辑不变。

补丁目标与方法签名针对 RWPP Client 2.2.2；其他 RWPP 版本若调整 `SettingsScreen` 方法或客户端分支布局，补丁可能跳过，不会故意改写不匹配的类。

## 源码结构

- `GameStartAlertExtension.java`：扩展入口、配置读写、事件订阅和客户端设置控件。
- `ClientSettingsSectionPatch.java`：RWML ClassFilePatch，向 `rwpp-client` 原生设置分类增加注册区块渲染。
- `SoundPlayer.java`：提示音播放。
- `WindowsTaskbarAlert.java`：Windows 任务栏闪烁。
- `META-INF/rwml/class-patches.properties`：声明 SettingsScreen 补丁目标。

## 编译

使用 JDK 17 或更新版本及 Gradle：

```shell
gradle clean jar
```

依赖位于 `libs/`，均通过 `compileOnly` 引用，不会打入扩展 JAR。

## 设置项

1. 游戏开始提示音
2. 任务栏闪黄提醒
3. 自定义 WAV 文件路径（选择自定义声音时使用）
4. 试听当前提示音
