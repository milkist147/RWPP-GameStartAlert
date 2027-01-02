# 更新记录

## 1.2.4

- 修复自定义 OGG 路径输入框无法输入的问题：将 RWPP `AeroSettingTextField` 的 `lengthLimitCount` 从误传的 `0` 改为 `Integer.MAX_VALUE`，允许正常输入路径文本。
- 此修复仅调整拓展自身调用官方文本框 API 时传入的字符长度上限；不修改 RWPP / RWML，不使用 Mixin、ASM、ClassFilePatch、反射或页面补丁。
- 保留 1.2.3 的 RWML 1.0.5 + RWPP 2.3.1 兼容基准、客户端设置位置、设置状态同步、游戏开始事件、音频、Windows SAPI 语音、任务栏闪烁及既有配置键。

## 1.2.3

- 兼容基准升级为 RWML 1.0.5 + RWPP 2.3.1。
- 设置区块从 `graphics` 改为 `rwpp-client`，显示在「设置 → 客户端」。
- 使用 Compose `MutableState` 管理设置草稿，修复下拉菜单选项和 OGG 路径文本不能即时刷新的问题。
- 使用 RWPP 2.3.1 的公开 `AeroSettingTextField` 可编辑重载，并明确传入 `enabled = true`。
- 拓展介绍改为：在游戏开始时触发Windows任务栏图标闪烁提示，并播放一段提示音。提示音可以自定义。
- 作者保持为 ChatGPT、milkist。
- 不修改 RWPP / RWML 本体，不使用 Mixin、ASM、ClassFilePatch、SettingsScreen 补丁或 Compose 反射。
- 保留 1.2.2 的游戏开始事件、GameSoundPool 音频、Windows SAPI 语音、任务栏闪烁和既有配置键。

## 1.2.2

- 修复 1.2.1 点击「游戏开始提示音」下拉选项时导致游戏崩溃的问题。
- 为 AeroSettingDropDown 显式提供非空 `isItemEnabled` 回调；所有提示音选项均返回可用。
- 保持 SettingsSections 注册到 `graphics` 分类。
- 不修改或重新打包 RWPP/RWML，不加入 Mixin、ASM、ClassFilePatch 或 RWPP 页面补丁。

## 1.2.1

- 设置入口从 ExtensionSettings 的「拓展 → 已加载拓展」调整为 SettingsSections 的「设置 → 图像（graphics）」分类。
- 参考 RWPP 官方 Graphics 拓展的 SettingsSection 注册方式。
- 增加设置页面的修改检测、保存和放弃修改处理。
- 保留 1.2.0 的 StartGameEvent、EventOwner、GameSoundPool、OGG 内容哈希缓存、Windows SAPI 语音和任务栏闪烁。

## 1.2.0

- 以 RWML 1.0.5 + RWPP 2.2.2 为兼容基准。
- 移除 SettingsScreen ASM/ClassFilePatch 注册与补丁类。
- 使用 RWPP ExtensionSettings 和 GameSoundPool 公共接口。
- 保留旧版配置键，兼容已有设置。
