# 1.1.3 OGG 改写阶段

`PatchGameStartAlert.java` 是 1.1.3 的 ASM 改写器：从 1.1.2 WAV 版本出发，将用户可见 WAV 字符串和 `.wav` 后缀改为 OGG，并把 WAV 文件类型验证引用改为 Vorbis SPI 的 OGG 文件类型。对应 1.1.2/1.1.3 JAR 保存在 `history/release-jars/`。
