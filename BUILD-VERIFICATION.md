# 1.2.5 构建与验证记录

## 构建目标

- Java 编译目标：Java 17（`javac --release 17`）
- RWML：1.0.5 mapped `game-lib.jar`
- RWPP：2.3.1 unified extension JAR
- 设置分类：`rwpp-client`

## 本次构建检查

- 使用 RWML 1.0.5 和 RWPP 2.3.1 用户提供的 JAR 作为只读 classpath。
- 编译拓展自己的所有 Java 源文件。
- 核对 `ExtensionFileBridge.getOpenDocument()` 与 `getReleaseImportedDocument()` 的公开签名。
- 核对 RWPP 2.3.1 的公开 `AeroButton` JVM 签名；Java 桥接代码通过精确的公开 `MethodHandle` 查找调用。
- 核对官方 Aero 设置控件参数，特别是 `AeroSettingTextField` 的 `enabled = true` 与 `lengthLimitCount = Integer.MAX_VALUE`。
- 静态检查 JAR 中的扩展描述符、类文件、文件选择、试听、随机音库代码路径。
- 检查 JAR 未包含 RWPP、RWML、Kotlin、Compose 或 JNA 宿主实现类。
- 检查未加入 RWML patch 注册文件、SettingsScreen 补丁类或 Mixin / ASM 相关依赖。

## 验证边界

本次编译和静态包检查不等同于在 Rusted Warfare / RWPP 真实图形界面中运行。当前构建环境没有启动用户的游戏客户端，因此**尚未验证**系统文件对话框是否在实际游戏窗口中正常弹出、试听是否能在实际音频设备上播放、以及随机音库能否在每次游戏开始事件中正确选取和播放。请在游戏中进行最终实测。
