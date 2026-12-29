# 1.1.4 PCM 解码阶段

`OggPcmPlayback.java` 使用游戏自带 `OggInputStream` 把 OGG/Vorbis 完整解码为 16-bit little-endian PCM；`PatchGameStartAlert.java` 将原 `SoundPlayer.playFile(File, Session)` 指向该实现。1.1.4 基础 JAR 位于仓库根目录 `base/`。
