# 1.1.5 构建与回归验证记录

验证日期：2026-12-29

## 编译

- 使用 JDK 21 编译，目标字节码版本为 Java 17（`javac --release 17`）。
- 完整 `src/main/java` 的 8 个 Java 源文件成功编译。
- 生产补丁器 `PatchGameStartAlert115.java` 成功编译并运行。
- 从 `base/RWPP-GameStartAlert-1.1.4-OGG.jar` 生成 1.1.5 JAR；输出包含更新后的 `SoundPlayer` 和新增的 `OggPcmPlayback`、`ClipPlaybackWaiter`。

## 播放等待回归测试

使用动态代理模拟 Java Sound `Clip`：

- `Clip.start()` 返回后，`isRunning()` 与 `isActive()` 始终返回 `false`。
- START 事件延迟发送。
- STOP 事件在模拟音频完整播放后发送。
- 测试验证等待器不会因启动后立即读到 `isRunning=false` 而提前返回，并检查最终帧位置达到 `44100/44100`。

结果：连续 3 次均通过。

可在 Windows 开发环境执行 `test-playback-wait.bat` 重跑。

## OGG 解码

使用游戏自带 `com.corrodinggames.rts.java.audio.lwjgl.OggInputStream` 对不同长度 OGG/Vorbis 样本进行解码；0.25 秒、1.47 秒、5 秒的样本均到达解码末尾，输出 PCM 字节数按声道帧大小对齐。

## 验证范围说明

以上包含源码编译、补丁构建、解码样本验证和模拟 Clip 事件时序测试。没有在用户的 Windows 游戏进程和真实声卡上直接运行 1.1.5，因此真实设备播放仍需安装后验证。
