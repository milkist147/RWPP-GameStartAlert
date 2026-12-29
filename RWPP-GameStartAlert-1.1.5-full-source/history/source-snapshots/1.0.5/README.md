# RWPP 游戏开始提示器 1.0.5

适配 RWML 1.0.5 / RWPP 2.2.0。

## 1.0.5 更新

- 将“游戏开始提示音”选择下拉控件从扩展专属设置面板迁移至 RWPP SettingsSection，category 使用 `client`，目标位置为“设置 → 客户端”。
- 保留 1.0.3 已经在用户环境验证成功的任务栏闪黄代码及 StartGameEvent 触发逻辑。
- 任务栏闪黄开关、自定义 WAV 路径与试听动作仍保留在扩展专属设置项。
- Windows SAPI 副官语音尚未修复，本版本不处理此项。

## 编译

Java 17。`libs` 内为 RWPP 2.2.0 API、RWML 1.0.5 compile-only 参考 JAR，以及仅供 Java 编译器解析 API 签名的 Compose stub JAR（该 stub 不打入扩展 JAR，也不在游戏运行时使用）。执行 `gradle clean jar`，产物位于 `build/libs/`。

说明：本项目采用 `SettingsSection.category="client"` 注册客户端设置项；实际在客户端页面的呈现需在 RWPP 2.2.0 运行环境验证。
