# 更新记录

## 1.1.5
- 修复 Clip.start() 后 isRunning() 暂时为 false 导致立即关闭的问题。
- 使用 LineEvent START/STOP 事件等待异步播放生命周期。
- STOP 后检查播放帧位置，避免未播完整就报告成功。
- 保留 1.1.4 的游戏原生 OGG/Vorbis→PCM 解码流程。
- 整理并补充当前完整 Java 源码、历史源码快照和 1.1.3/1.1.4 补丁源码。

## 1.1.4
- 使用游戏原生 OggInputStream 将 OGG/Vorbis 解码为 PCM，再传入 Java Sound Clip。

## 1.1.3
- 将自定义 WAV 选择与验证流程改为 OGG/Vorbis。
- 增加自定义 OGG 诊断日志。

## 1.1.2
- 自定义 WAV 文件选择器、RWPP 客户端设置页面与诊断日志。
