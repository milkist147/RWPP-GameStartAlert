package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.Extension;
import io.github.rwml.api.ExtensionContext;
import io.github.rwpp.api.event.EventOwner;
import io.github.rwpp.api.event.EventPriority;
import io.github.rwpp.api.event.GlobalEventChannel;
import io.github.rwpp.api.event.events.StartGameEvent;
import io.github.rwpp.api.ui.core.ExtensionFileBridge;
import io.github.rwpp.api.ui.navigation.SettingsSection;
import io.github.rwpp.api.ui.navigation.SettingsSections;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * GameStartAlert 1.2.5.
 * Uses only public RWPP 2.3.1 extension, settings, file-picker and audio APIs.
 * It does not patch RWPP classes, use Mixin/ASM/ClassFilePatch, or modify RWPP files.
 */
public final class GameStartAlertExtension implements Extension {
    static final String[] SOUND_OPTIONS = {
            "关闭提示音", "清脆双音", "军事通讯音", "科幻电子音", "战斗警报音", "声呐提示音",
            "副官语音（Windows 语音）", "单个自定义 OGG 文件", "多个自定义 OGG（随机播放）"
    };

    private static final String KEY_SOUND = "soundIndex";
    private static final String KEY_FLASH = "taskbarFlash";
    // Preserve the historical property key so existing 1.1.x/1.2.x settings remain valid.
    private static final String KEY_CUSTOM = "customWavPath";
    private static final String KEY_RANDOM_COUNT = "randomOgg.count";
    private static final String KEY_RANDOM_ITEM_PREFIX = "randomOgg.file.";
    private static final int MAX_RANDOM_SOUNDS = 64;
    private static final long MAX_CUSTOM_AUDIO_BYTES = 32L * 1024L * 1024L;

    private final Properties config = new Properties();
    private final Object randomLock = new Object();
    private Path configFile;
    private Path voiceWavPath;
    private ExtensionContext context;
    private GameStartAudio audio;
    private VoiceWavePreparer voicePreparer;
    private GameStartAlertSettingsUi settingsUi;
    private volatile SettingsDraft settingsDraft;
    private volatile SettingsDraft editBaseline;
    private String lastRandomPath;

    @Override
    public void onLoad(ExtensionContext context) {
        this.context = context;
        this.configFile = context.dataDirectory().resolve("settings.properties");
        this.voiceWavPath = context.dataDirectory().resolve("game-start-voice.wav");
        loadConfig();
        this.settingsDraft = readDraftFromConfig();

        this.audio = new GameStartAudio(context);
        this.voicePreparer = new VoiceWavePreparer(
                context,
                voiceWavPath,
                status -> {
                    AudioDiagnosticLogger.note(context, "Windows voice preparation: " + status);
                    context.log("GameStartAlert 1.2.5: " + status);
                });

        // A prior single-file custom OGG setting is copied into the random library
        // once, so users upgrading from 1.2.4 can try the new mode immediately.
        migrateLegacyOggIntoRandomLibrary();

        registerClientSettingsSection(context);
        if (readInt(KEY_SOUND, 1) == 6) {
            voicePreparer.prepare();
        }

        AudioDiagnosticLogger.logStartup(context);
        registerStartGameListener(context);
        context.log("GameStartAlert 1.2.5 loaded. Official RWPP 2.3.1 settings, file-picker and audio APIs are enabled.");
    }

    /** Registers the extension's settings inside RWPP's official Client category. */
    private void registerClientSettingsSection(ExtensionContext context) {
        this.settingsUi = new GameStartAlertSettingsUi(this);
        SettingsSection section = new SettingsSection(
                "cn.milkkfc.rwpp.gamestartalert",
                "rwpp-client",
                180,
                () -> {
                    SettingsDraft captured = readDraftFromConfig();
                    settingsDraft = captured.copy();
                    editBaseline = captured.copy();
                    settingsUi.setDraft(captured);
                    return Unit.INSTANCE;
                },
                () -> {
                    SettingsDraft baseline = editBaseline;
                    return baseline != null && !baseline.equals(settingsDraft);
                },
                () -> {
                    if (saveDraftToConfig()) {
                        SettingsDraft saved = settingsDraft == null ? readDraftFromConfig() : settingsDraft.copy();
                        editBaseline = saved;
                        settingsUi.setDraft(saved);
                        if (saved.soundIndex == 6 && voicePreparer != null) {
                            voicePreparer.prepare();
                        }
                    }
                    return Unit.INSTANCE;
                },
                () -> {
                    SettingsDraft baseline = editBaseline;
                    if (baseline != null) {
                        settingsDraft = baseline.copy();
                        settingsUi.setDraft(baseline);
                    }
                    return Unit.INSTANCE;
                },
                settingsUi
        );
        context.own(SettingsSections.INSTANCE.register(section));
    }

    SettingsDraft getSettingsDraft() {
        SettingsDraft current = settingsDraft;
        return current == null ? readDraftFromConfig() : current.copy();
    }

    void updateDraftSound(int selected) {
        SettingsDraft current = getSettingsDraft();
        settingsDraft = new SettingsDraft(
                clamp(selected, 0, SOUND_OPTIONS.length - 1), current.taskbarFlash,
                current.customOggPath, current.randomOggFiles, current.selectedRandomFileIndex);
    }

    void updateDraftTaskbarFlash(boolean enabled) {
        SettingsDraft current = getSettingsDraft();
        settingsDraft = new SettingsDraft(current.soundIndex, enabled, current.customOggPath,
                current.randomOggFiles, current.selectedRandomFileIndex);
    }

    void updateDraftCustomOggPath(String path) {
        SettingsDraft current = getSettingsDraft();
        settingsDraft = new SettingsDraft(current.soundIndex, current.taskbarFlash,
                path == null ? "" : path, current.randomOggFiles, current.selectedRandomFileIndex);
    }

    void updateDraftSelectedRandomFile(int selected) {
        SettingsDraft current = getSettingsDraft();
        settingsDraft = new SettingsDraft(current.soundIndex, current.taskbarFlash, current.customOggPath,
                current.randomOggFiles, clamp(selected, 0, Math.max(0, current.randomOggFiles.size() - 1)));
    }

    /** Opens the RWPP-hosted document picker and imports one OGG into extension-owned storage. */
    void browseOggFile(boolean addToRandomLibrary) {
        ExtensionFileBridge bridge = ExtensionFileBridge.INSTANCE;
        Function1<Function1<? super File, Unit>, Unit> picker = bridge.getOpenDocument();
        if (picker == null) {
            logUiError("RWPP 2.3.1 文件选择服务当前不可用。请确认在桌面端游戏客户端中打开设置。", null);
            return;
        }

        Function1<File, Unit> resultHandler = selectedFile -> {
            File importedDocument = null;
            try {
                importedDocument = selectedFile;
                if (importedDocument == null) {
                    logUiError("文件选择器没有返回文件。", null);
                    return Unit.INSTANCE;
                }

                Path ownedPath = copyOggIntoExtensionData(importedDocument.toPath());
                SettingsDraft current = getSettingsDraft();
                if (addToRandomLibrary) {
                    List<String> updated = new ArrayList<>(current.randomOggFiles);
                    String ownedValue = ownedPath.toAbsolutePath().normalize().toString();
                    if (updated.stream().noneMatch(existing -> sameContentFile(existing, ownedValue))) {
                        if (updated.size() >= MAX_RANDOM_SOUNDS) {
                            logUiError("随机音库最多保存 " + MAX_RANDOM_SOUNDS + " 个提示音。", null);
                            return Unit.INSTANCE;
                        }
                        updated.add(ownedValue);
                    }
                    settingsDraft = new SettingsDraft(current.soundIndex, current.taskbarFlash,
                            current.customOggPath, updated, Math.max(0, updated.size() - 1));
                    AudioDiagnosticLogger.note(context, "Imported OGG into random sound library: " + ownedPath);
                    updateUiStatus("已添加：" + displayName(ownedValue) + "。点击设置页面的保存按钮后生效。");
                    context.log("GameStartAlert 1.2.5: OGG 已添加到随机提示音库。请点击设置页面的保存按钮。");
                } else {
                    settingsDraft = new SettingsDraft(current.soundIndex, current.taskbarFlash,
                            ownedPath.toAbsolutePath().normalize().toString(), current.randomOggFiles,
                            current.selectedRandomFileIndex);
                    AudioDiagnosticLogger.note(context, "Selected single custom OGG: " + ownedPath);
                    updateUiStatus("已选择：" + displayName(ownedPath.toString()) + "。点击设置页面的保存按钮后生效。");
                    context.log("GameStartAlert 1.2.5: 已选择自定义 OGG 文件。请点击设置页面的保存按钮。");
                }
                if (settingsUi != null) settingsUi.setDraft(getSettingsDraft());
            } catch (Throwable error) {
                logUiError("导入 OGG 文件失败：" + safeMessage(error), error);
            } finally {
                if (importedDocument != null) {
                    Function1<File, Unit> release = bridge.getReleaseImportedDocument();
                    if (release != null) {
                        try { release.invoke(importedDocument); }
                        catch (Throwable releaseError) {
                            AudioDiagnosticLogger.note(context, "Unable to release imported document: " + releaseError);
                        }
                    }
                }
            }
            return Unit.INSTANCE;
        };

        try {
            // This is the same public RWPP file-picker callback used by the 1.1.5 release.
            // The selected file is validated locally because the legacy bridge has no filter argument.
            picker.invoke(resultHandler);
        } catch (Throwable error) {
            logUiError("无法打开 RWPP 文件选择器：" + safeMessage(error), error);
        }
    }

    void previewCurrentSound() {
        SettingsDraft draft = getSettingsDraft();
        if (draft.soundIndex == 6) {
            previewWindowsVoice();
            return;
        }
        if (draft.soundIndex == 8) {
            String chosen = chooseRandomPath(draft.randomOggFiles);
            if (chosen == null) {
                logUiError("随机音库目前没有可用的 OGG 文件。请先添加至少一个文件。", null);
                return;
            }
            audio.play(8, chosen, context, "settings-preview-random-ogg");
            return;
        }
        audio.play(draft.soundIndex, draft.customOggPath, context, "settings-preview");
    }

    void previewSelectedRandomSound() {
        SettingsDraft draft = getSettingsDraft();
        if (draft.randomOggFiles.isEmpty()) {
            logUiError("随机音库目前没有可试听的 OGG 文件。", null);
            return;
        }
        int index = clamp(draft.selectedRandomFileIndex, 0, draft.randomOggFiles.size() - 1);
        audio.play(8, draft.randomOggFiles.get(index), context, "settings-preview-selected-random-ogg");
    }

    void removeSelectedRandomSound() {
        SettingsDraft current = getSettingsDraft();
        if (current.randomOggFiles.isEmpty()) return;
        int selected = clamp(current.selectedRandomFileIndex, 0, current.randomOggFiles.size() - 1);
        List<String> updated = new ArrayList<>(current.randomOggFiles);
        String removed = updated.remove(selected);
        settingsDraft = new SettingsDraft(current.soundIndex, current.taskbarFlash, current.customOggPath,
                updated, Math.max(0, Math.min(selected, updated.size() - 1)));
        if (settingsUi != null) settingsUi.setDraft(getSettingsDraft());
        updateUiStatus("已从随机音库移除：" + displayName(removed) + "。点击保存后生效；文件本身不会被删除。");
        AudioDiagnosticLogger.note(context, "Removed OGG from random library draft: " + removed);
        context.log("GameStartAlert 1.2.5: 已从随机音库列表移除该声音。点击保存后生效；文件本身不会被删除。");
    }

    private void previewWindowsVoice() {
        if (voicePreparer == null) return;
        voicePreparer.prepare();
        Thread worker = new Thread(() -> {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);
            while (System.nanoTime() < deadline) {
                try {
                    if (Files.isRegularFile(voiceWavPath) && Files.size(voiceWavPath) >= 44) {
                        audio.play(6, "", context, "settings-preview-windows-voice");
                        return;
                    }
                    Thread.sleep(200L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (IOException error) {
                    AudioDiagnosticLogger.note(context, "Waiting for SAPI preview WAV failed: " + error);
                    return;
                }
            }
            logUiError("Windows 语音仍未准备完成。请查看 GameStartAlert 诊断日志，或稍后再试听。", null);
        }, "GameStartAlert-Voice-Preview");
        worker.setDaemon(true);
        worker.start();
    }

    private void migrateLegacyOggIntoRandomLibrary() {
        // Run only once. If a user later deliberately empties the library, do not
        // silently repopulate it from the old single-file setting on every launch.
        synchronized (this) {
            if (Boolean.parseBoolean(config.getProperty("randomOgg.legacyMigrationDone", "false"))) return;
            config.setProperty("randomOgg.legacyMigrationDone", "true");
        }

        List<String> current = readRandomOggFilesFromConfig();
        if (!current.isEmpty()) {
            try {
                synchronized (this) { persistConfigProperties(); }
            } catch (IOException error) {
                AudioDiagnosticLogger.note(context, "Unable to persist legacy migration marker: " + error);
            }
            return;
        }

        String legacyPath = readString(KEY_CUSTOM, "").trim();
        if (legacyPath.isEmpty()) {
            try { synchronized (this) { persistConfigProperties(); } }
            catch (IOException error) { AudioDiagnosticLogger.note(context, "Unable to persist migration marker: " + error); }
            return;
        }
        try {
            Path source = Path.of(legacyPath);
            if (!source.isAbsolute()) {
                source = Path.of(System.getProperty("user.dir", ".")).resolve(source);
            }
            if (!Files.isRegularFile(source)) {
                synchronized (this) { persistConfigProperties(); }
                return;
            }
            Path copied = copyOggIntoExtensionData(source);
            String ownedPath = copied.toAbsolutePath().normalize().toString();
            synchronized (this) {
                config.setProperty(KEY_RANDOM_COUNT, "1");
                config.setProperty(KEY_RANDOM_ITEM_PREFIX + "0", ownedPath);
                // Keep single-file mode working even if the original source file is moved.
                config.setProperty(KEY_CUSTOM, ownedPath);
                persistConfigProperties();
            }
            AudioDiagnosticLogger.note(context, "Migrated legacy custom OGG into random library and extension-owned storage: " + copied);
        } catch (Throwable error) {
            AudioDiagnosticLogger.note(context, "Legacy OGG migration skipped: " + error);
            try { synchronized (this) { persistConfigProperties(); } }
            catch (IOException persistError) { AudioDiagnosticLogger.note(context, "Unable to persist migration marker: " + persistError); }
        }
    }

    private Path copyOggIntoExtensionData(Path source) throws IOException {
        GameStartAudio.validateOgg(source.toFile());
        long size = Files.size(source);
        if (size < 64 || size > MAX_CUSTOM_AUDIO_BYTES) {
            throw new IOException("OGG 文件大小必须在 64 字节至 32 MiB 之间。");
        }
        byte[] bytes = Files.readAllBytes(source);
        String hash = sha256(bytes);
        String originalName = source.getFileName() == null ? "custom.ogg" : source.getFileName().toString();
        String safeName = originalName.replaceAll("[^\\p{L}\\p{N}._ -]", "_").trim();
        if (safeName.isEmpty() || !safeName.toLowerCase(Locale.ROOT).endsWith(".ogg")) safeName = "custom.ogg";
        if (safeName.length() > 100) safeName = safeName.substring(safeName.length() - 100);

        Path directory = context.dataDirectory().resolve("sounds");
        Files.createDirectories(directory);
        Path destination = directory.resolve(hash.substring(0, 16) + "-" + safeName).normalize();
        if (!destination.startsWith(directory.normalize())) throw new IOException("目标文件名无效。");
        if (!source.toAbsolutePath().normalize().equals(destination.toAbsolutePath().normalize())
                && (!Files.isRegularFile(destination) || Files.size(destination) != bytes.length)) {
            Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
        }
        GameStartAudio.validateOgg(destination.toFile());
        return destination;
    }

    private static boolean sameContentFile(String existingPath, String newPath) {
        try {
            Path left = Path.of(existingPath);
            Path right = Path.of(newPath);
            return left.getFileName().toString().equals(right.getFileName().toString());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String sha256(byte[] bytes) throws IOException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte value : digest) result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            return result.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IOException("Java runtime does not provide SHA-256.", impossible);
        }
    }

    private void registerStartGameListener(ExtensionContext context) {
        EventOwner owner = new EventOwner(context);
        context.own(owner);

        Function2<StartGameEvent, Continuation<? super Unit>, Object> callback = (event, continuation) -> {
            context.log("GameStartAlert 1.2.5: StartGameEvent received.");

            if (isWindows() && readBoolean(KEY_FLASH, true)) {
                try {
                    WindowsTaskbarAlert.flashCurrentProcessWindow();
                } catch (Throwable error) {
                    context.log("GameStartAlert 1.2.5: taskbar reminder failed; audio will still be attempted.", error);
                }
            }

            try {
                int choice = readInt(KEY_SOUND, 1);
                if (choice == 8) {
                    List<String> library = readRandomOggFilesFromConfig();
                    String selected = chooseRandomPath(library);
                    if (selected == null) {
                        AudioDiagnosticLogger.note(context, "Random OGG mode selected, but no valid library item is available.");
                        context.log("GameStartAlert 1.2.5: 随机音库为空或文件不可用，未播放自定义提示音。");
                    } else {
                        AudioDiagnosticLogger.note(context, "Random OGG choice: " + selected);
                        audio.play(8, selected, context, "start-game-event-random-ogg");
                    }
                } else {
                    audio.play(choice, readString(KEY_CUSTOM, ""), context, "start-game-event");
                }
            } catch (Throwable error) {
                context.log("GameStartAlert 1.2.5: audio handler failed.", error);
            }
            return Unit.INSTANCE;
        };

        GlobalEventChannel.Companion.subscribeGlobalAlways(
                StartGameEvent.class, owner, EmptyCoroutineContext.INSTANCE, EventPriority.NORMAL, callback);
    }

    private String chooseRandomPath(List<String> candidates) {
        if (candidates == null || candidates.isEmpty()) return null;
        List<String> valid = new ArrayList<>();
        for (String candidate : candidates) {
            try {
                Path path = Path.of(candidate);
                if (Files.isRegularFile(path) && Files.isReadable(path)) valid.add(path.toAbsolutePath().normalize().toString());
            } catch (Throwable ignored) {}
        }
        if (valid.isEmpty()) return null;

        synchronized (randomLock) {
            int selected;
            if (valid.size() > 1 && lastRandomPath != null) {
                List<String> alternatives = new ArrayList<>(valid);
                alternatives.removeIf(lastRandomPath::equals);
                if (!alternatives.isEmpty()) {
                    selected = ThreadLocalRandom.current().nextInt(alternatives.size());
                    lastRandomPath = alternatives.get(selected);
                    return lastRandomPath;
                }
            }
            selected = ThreadLocalRandom.current().nextInt(valid.size());
            lastRandomPath = valid.get(selected);
            return lastRandomPath;
        }
    }

    private synchronized SettingsDraft readDraftFromConfig() {
        return new SettingsDraft(
                clamp(readInt(KEY_SOUND, 1), 0, SOUND_OPTIONS.length - 1),
                readBoolean(KEY_FLASH, true),
                readString(KEY_CUSTOM, ""),
                readRandomOggFilesFromConfig(),
                readInt("randomOgg.selected", 0));
    }

    private synchronized List<String> readRandomOggFilesFromConfig() {
        int count = clamp(readInt(KEY_RANDOM_COUNT, 0), 0, MAX_RANDOM_SOUNDS);
        List<String> paths = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            String path = config.getProperty(KEY_RANDOM_ITEM_PREFIX + index, "").trim();
            if (!path.isEmpty()) paths.add(path);
        }
        return paths;
    }

    private synchronized boolean saveDraftToConfig() {
        SettingsDraft current = getSettingsDraft();
        Properties updated = new Properties();
        updated.putAll(config);
        updated.setProperty(KEY_SOUND, Integer.toString(current.soundIndex));
        updated.setProperty(KEY_FLASH, Boolean.toString(current.taskbarFlash));
        updated.setProperty(KEY_CUSTOM, current.customOggPath);
        updated.setProperty(KEY_RANDOM_COUNT, Integer.toString(current.randomOggFiles.size()));
        updated.setProperty("randomOgg.selected", Integer.toString(current.selectedRandomFileIndex));
        for (String key : new ArrayList<>(updated.stringPropertyNames())) {
            if (key.startsWith(KEY_RANDOM_ITEM_PREFIX)) updated.remove(key);
        }
        for (int index = 0; index < current.randomOggFiles.size(); index++) {
            updated.setProperty(KEY_RANDOM_ITEM_PREFIX + index, current.randomOggFiles.get(index));
        }
        try {
            Files.createDirectories(configFile.getParent());
            try (var output = Files.newOutputStream(configFile)) {
                updated.store(output, "RWPP Game Start Alert settings");
            }
            config.clear();
            config.putAll(updated);
            return true;
        } catch (IOException error) {
            if (context != null) context.log("GameStartAlert 1.2.5: could not save settings.", error);
            return false;
        }
    }

    private synchronized void persistConfigProperties() throws IOException {
        Files.createDirectories(configFile.getParent());
        try (var output = Files.newOutputStream(configFile)) {
            config.store(output, "RWPP Game Start Alert settings");
        }
    }

    private synchronized void loadConfig() {
        try {
            Files.createDirectories(configFile.getParent());
            if (Files.exists(configFile)) {
                try (var input = Files.newInputStream(configFile)) { config.load(input); }
            }
        } catch (IOException error) {
            context.log("GameStartAlert 1.2.5: could not load settings.", error);
        }
        config.putIfAbsent(KEY_SOUND, "1");
        config.putIfAbsent(KEY_FLASH, "true");
        config.putIfAbsent(KEY_CUSTOM, "");
        config.putIfAbsent(KEY_RANDOM_COUNT, "0");
    }

    private synchronized String readString(String key, String fallback) {
        return config.getProperty(key, fallback);
    }

    private synchronized int readInt(String key, int fallback) {
        try { return Integer.parseInt(config.getProperty(key, Integer.toString(fallback))); }
        catch (NumberFormatException ignored) { return fallback; }
    }

    private synchronized boolean readBoolean(String key, boolean fallback) {
        String value = config.getProperty(key);
        if (value == null) return fallback;
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        return fallback;
    }

    private void updateUiStatus(String message) {
        if (settingsUi != null) settingsUi.setStatus(message);
    }

    private void logUiError(String message, Throwable error) {
        updateUiStatus(message);
        AudioDiagnosticLogger.note(context, "Settings action: " + message + (error == null ? "" : " | " + error));
        try {
            if (error == null) context.log("GameStartAlert 1.2.5: " + message);
            else context.log("GameStartAlert 1.2.5: " + message, error);
        } catch (Throwable ignored) {}
    }

    private static String safeMessage(Throwable error) {
        String message = error == null ? null : error.getMessage();
        return message == null || message.isBlank() ? String.valueOf(error) : message;
    }

    static String displayName(String path) {
        try {
            Path file = Path.of(path);
            Path name = file.getFileName();
            return name == null ? path : name.toString();
        } catch (Throwable ignored) { return path; }
    }

    static final class SettingsDraft {
        final int soundIndex;
        final boolean taskbarFlash;
        final String customOggPath;
        final List<String> randomOggFiles;
        final int selectedRandomFileIndex;

        SettingsDraft(int soundIndex, boolean taskbarFlash, String customOggPath,
                      List<String> randomOggFiles, int selectedRandomFileIndex) {
            this.soundIndex = soundIndex;
            this.taskbarFlash = taskbarFlash;
            this.customOggPath = customOggPath == null ? "" : customOggPath;
            this.randomOggFiles = List.copyOf(randomOggFiles == null ? List.of() : randomOggFiles);
            this.selectedRandomFileIndex = Math.max(0, selectedRandomFileIndex);
        }

        SettingsDraft copy() {
            return new SettingsDraft(soundIndex, taskbarFlash, customOggPath, randomOggFiles, selectedRandomFileIndex);
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof SettingsDraft that)) return false;
            return soundIndex == that.soundIndex && taskbarFlash == that.taskbarFlash
                    && selectedRandomFileIndex == that.selectedRandomFileIndex
                    && customOggPath.equals(that.customOggPath)
                    && randomOggFiles.equals(that.randomOggFiles);
        }

        @Override public int hashCode() {
            return java.util.Objects.hash(soundIndex, taskbarFlash, customOggPath,
                    randomOggFiles, selectedRandomFileIndex);
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows");
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
