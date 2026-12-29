# 游戏开始提示器：版本与源码保存索引

| 版本 | 已保存的源码材料 | 状态说明 |
|---|---|---|
| 1.0.0–1.0.4 | 本次无法取得原始 JAR 字节或 `.java` 文件 | 不在本包伪造源码；Library 中虽有旧条目，但原始文件无法导出 |
| 1.0.5 | 完整原始工程源码快照 | 原始 ZIP 解出的 Java、资源、README 和构建描述；未重复收录大型 `libs/*.jar` |
| 1.0.6 | 完整原始工程源码快照 | 同上 |
| 1.0.7 | 完整原始工程源码快照 | 同上 |
| 1.0.8 | 完整原始工程源码快照 | 同上 |
| 1.0.9 | `GameStartAlertExtension.java` 原文件 | 另保留发布 JAR；其他源码未完整保存 |
| 1.1.0 | 发布 JAR | 未找到独立原始源码包 |
| 1.1.1 | 发布 JAR | 未找到独立原始源码包 |
| 1.1.2 | 多个 Java 类恢复版 + 发布 JAR | 根据保留源码和字节码信息恢复，非当时原始源码副本 |
| 1.1.3 | `PatchGameStartAlert.java` ASM 改写器 + 发布 JAR | 这一版以对 1.1.2 JAR 的字节码补丁完成 WAV→OGG 改造；补丁源码已纳入本包 |
| 1.1.4 | `OggPcmPlayback.java`、ASM 补丁器、1.1.3 基础 JAR + 发布 JAR | OGG/Vorbis 原生解码为 PCM 的增量源码材料 |
| 1.1.5 | `src/main/java` 全部当前 Java 源文件、构建脚本、回归测试、1.1.4 基础 JAR + 发布 JAR | 本包当前主源码版本；新增事件驱动 Clip 等待器 |

## 目录对应关系

- `source-snapshots/1.0.5` 至 `1.0.8`：完整历史原始源码快照。
- `source-snapshots/1.0.9`：保存下来的独立 Java 源文件。
- `source-snapshots/1.1.2-recovered`：恢复版源码，见目录内 `RECOVERY_NOTES.md`。
- `patches/1.1.3`：1.1.3 的 OGG 改写补丁源码。
- `patches/1.1.4`：1.1.4 的 PCM 解码源码和打包补丁。
- 根目录 `../src/main/java`：当前 1.1.5 完整 Java 源码。
- `release-jars`：可取得的历代发布 JAR。
