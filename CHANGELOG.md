# 更新记录

## 1.2.5

- 在设置 → 客户端恢复「试听当前提示音」，支持试听内置声音、Windows SAPI 语音、单个自定义 OGG，以及随机音库抽取结果。
- 使用 RWPP 2.3.1 公开 `ExtensionFileBridge.getOpenDocument()` 实现 OGG 文件选择，并在复制到拓展数据目录后释放导入的临时文档资源。
- 新增多 OGG 随机音库，最多 64 项；游戏开始时从可用文件中随机选择，并尽量避免连续播放同一项。
- 增加随机音库条目的单独试听、添加和移除操作。
- 首次升级时将有效的 1.2.4 单文件 OGG 自动复制到拓展数据目录并加入随机音库；保留原来的单文件模式和配置键。
- 为旧文件迁移增加一次性标记，避免用户主动清空音库后在下次启动时被自动重新填充。
- 保留 1.2.4 的路径文本输入修复（`lengthLimitCount = Integer.MAX_VALUE`）、保存 / 放弃修改流程及 RWPP 2.3.1 客户端设置分类。
- 只调用 RWPP 公开设置、按钮、文件选择和音频 API；不修改 RWPP / RWML，不使用 Mixin、ASM、ClassFilePatch 或 SettingsScreen 补丁。

## 1.2.4

- 修复自定义 OGG 路径输入框无法输入的问题：将 RWPP `AeroSettingTextField` 的 `lengthLimitCount` 从误传的 `0` 改为 `Integer.MAX_VALUE`，允许正常输入路径文本。
- 此修复仅调整拓展自身调用官方文本框 API 时传入的字符长度上限；不修改 RWPP / RWML，不使用 Mixin、ASM、ClassFilePatch、反射或页面补丁。
- 保留 1.2.3 的 RWML 1.0.5 + RWPP 2.3.1 兼容基准、客户端设置位置、设置状态同步、游戏开始事件、音频、Windows SAPI 语音、任务栏闪烁及既有配置键。

## 1.2.3

- 兼容基准升级为 RWML 1.0.5 + RWPP 2.3.1。
- 设置区块注册到 `rwpp-client`，显示在「设置 → 客户端」。
- 使用 Compose `MutableState` 管理设置草稿，修复下拉菜单选项不能即时刷新的问题。
- 使用 RWPP 2.3.1 的公开 `AeroSettingTextField` 可编辑重载，并明确传入 `enabled = true`。
- 不修改 RWPP / RWML 本体，不使用 Mixin、ASM、ClassFilePatch 或 SettingsScreen 补丁。

## 1.2.2

- 修复 1.2.1 点击「游戏开始提示音」下拉选项时导致游戏崩溃的问题。
- 为 AeroSettingDropDown 显式提供非空 `isItemEnabled` 回调。

## 1.2.1

- 设置入口调整为 SettingsSections；当时注册在 `graphics` 分类。
- 增加设置页面的修改检测、保存和放弃修改处理。

## 1.2.0

- 以 RWML 1.0.5 + RWPP 2.2.2 为兼容基准。
- 移除 SettingsScreen ASM/ClassFilePatch 注册与补丁类。
- 使用 RWPP ExtensionSettings 和 GameSoundPool 公共接口。
