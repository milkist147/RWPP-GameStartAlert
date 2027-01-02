# 1.2.4 构建与验证记录

## 编译输入

- 用户提供的 RWML 1.0.5 映射 game-lib JAR（只读编译 classpath）
- 用户提供的 RWPP 2.3.1 统一拓展 JAR（只读编译 classpath）
- OpenJDK 21 编译器，使用 `--release 17` 生成 Java 17 兼容字节码

## 构建

拓展全部 Java 源码使用 `javac --release 17` 编译，复制资源后打包为独立拓展 JAR。RWPP / RWML / Kotlin / Compose / JNA 实现类不会复制进输出包。

## 本版源代码变更

- `AeroSettingTextField` 的 `lengthLimitCount` 从错误的 `0` 修正为 `Integer.MAX_VALUE`，解决文本框拒绝所有非空输入的问题。
- `enabled = true`、`MutableState<SettingsDraft>` 状态同步、`rwpp-client` 设置分类和其余功能均保持 1.2.3 不变。
- 拓展描述、作者和配置键保持不变；依赖声明仍为 `io.github.rwpp>=2.3.1`。
- 不修改 RWPP / RWML 本体，不使用 Mixin、ASM、ClassFilePatch、反射或 SettingsScreen 补丁。

## 静态验证

`tools/VerifyPackage.py` 检查：

- 拓展 ID、版本、作者、描述和依赖元数据。
- 必需的拓展编译类。
- `rwpp-client` 设置分类和 Compose 可观察状态绑定。
- 文本框 `enabled = true` 与 `lengthLimitCount = Integer.MAX_VALUE`。
- JAR 中不存在 RWML class-patch 注册、SettingsScreen 补丁或被打包的 RWPP / RWML / Kotlin / Compose / JNA 主机依赖实现类。

## 尚未验证

没有在用户的真实 Rusted Warfare 游戏进程中启动此版本。因此文本框的真实键盘输入、光标和输入法行为仍需用户实测；保存 / 放弃修改、声音播放、Windows SAPI 和任务栏闪烁也需要实机复测。
