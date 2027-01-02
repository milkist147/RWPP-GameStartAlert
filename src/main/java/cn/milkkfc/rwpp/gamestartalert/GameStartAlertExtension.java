package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.Extension;
import io.github.rwml.api.ExtensionContext;
import io.github.rwpp.api.event.EventOwner;
import io.github.rwpp.api.event.EventPriority;
import io.github.rwpp.api.event.GlobalEventChannel;
import io.github.rwpp.api.event.events.StartGameEvent;
import io.github.rwpp.api.ui.navigation.SettingsSection;
import io.github.rwpp.api.ui.navigation.SettingsSections;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function2;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * GameStartAlert 1.2.4.
 * Uses the public RWPP 2.3.1 settings-section, event and audio APIs.
 * Does not patch RWPP classes, use Mixin, or reflect into Compose internals.
 */
public final class GameStartAlertExtension implements Extension {
    static final String[] SOUND_OPTIONS = {
            "关闭提示音", "清脆双音", "军事通讯音", "科幻电子音", "战斗警报音", "声呐提示音",
            "副官语音（Windows 语音）", "自定义 OGG 文件"
    };

    private static final String KEY_SOUND = "soundIndex";
    private static final String KEY_FLASH = "taskbarFlash";
    // Preserve the 1.1.x key so an existing user-selected OGG path can be reused.
    private static final String KEY_CUSTOM = "customWavPath";

    private final Properties config = new Properties();
    private Path configFile;
    private ExtensionContext context;
    private GameStartAudio audio;
    private VoiceWavePreparer voicePreparer;
    private volatile SettingsDraft settingsDraft;
    private volatile SettingsDraft editBaseline;

    @Override
    public void onLoad(ExtensionContext context) {
        this.context = context;
        this.configFile = context.dataDirectory().resolve("settings.properties");
        loadConfig();
        this.settingsDraft = readDraftFromConfig();

        this.audio = new GameStartAudio(context);
        this.voicePreparer = new VoiceWavePreparer(
                context,
                context.dataDirectory().resolve("game-start-voice.wav"),
                status -> {
                    AudioDiagnosticLogger.note(context, "Windows voice preparation: " + status);
                    context.log("GameStartAlert 1.2.4: " + status);
                });

        registerClientSettingsSection(context);
        if (readInt(KEY_SOUND, 1) == 6) {
            voicePreparer.prepare();
        }

        AudioDiagnosticLogger.logStartup(context);
        registerStartGameListener(context);
        context.log("GameStartAlert 1.2.4 loaded. Uses RWPP 2.3.1 client settings section, event and audio APIs.");
    }

    /**
     * Registers the complete settings UI in RWPP's official Client settings section.
     * This relies on RWPP 2.3.1's public SettingsSections renderer; no RWPP class is
     * patched and no Compose implementation is accessed through reflection.
     */
    private void registerClientSettingsSection(ExtensionContext context) {
        final GameStartAlertSettingsUi content = new GameStartAlertSettingsUi(this);
        SettingsSection section = new SettingsSection(
                "cn.milkkfc.rwpp.gamestartalert",
                "rwpp-client",
                180,
                () -> {
                    SettingsDraft captured = readDraftFromConfig();
                    settingsDraft = captured.copy();
                    editBaseline = captured.copy();
                    content.setDraft(captured);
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
                        content.setDraft(saved);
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
                        content.setDraft(baseline);
                    }
                    return Unit.INSTANCE;
                },
                content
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
                clamp(selected, 0, SOUND_OPTIONS.length - 1), current.taskbarFlash, current.customOggPath);
    }

    void updateDraftTaskbarFlash(boolean enabled) {
        SettingsDraft current = getSettingsDraft();
        settingsDraft = new SettingsDraft(current.soundIndex, enabled, current.customOggPath);
    }

    void updateDraftCustomOggPath(String path) {
        SettingsDraft current = getSettingsDraft();
        settingsDraft = new SettingsDraft(
                current.soundIndex, current.taskbarFlash, path == null ? "" : path);
    }

    private synchronized SettingsDraft readDraftFromConfig() {
        return new SettingsDraft(
                clamp(readInt(KEY_SOUND, 1), 0, SOUND_OPTIONS.length - 1),
                readBoolean(KEY_FLASH, true),
                readString(KEY_CUSTOM, ""));
    }

    private synchronized boolean saveDraftToConfig() {
        SettingsDraft current = getSettingsDraft();
        Properties updated = new Properties();
        updated.putAll(config);
        updated.setProperty(KEY_SOUND, Integer.toString(current.soundIndex));
        updated.setProperty(KEY_FLASH, Boolean.toString(current.taskbarFlash));
        updated.setProperty(KEY_CUSTOM, current.customOggPath);
        try {
            Files.createDirectories(configFile.getParent());
            try (var output = Files.newOutputStream(configFile)) {
                updated.store(output, "RWPP Game Start Alert settings");
            }
            config.clear();
            config.putAll(updated);
            return true;
        } catch (IOException error) {
            if (context != null) context.log("GameStartAlert 1.2.4: could not save settings.", error);
            return false;
        }
    }

    static final class SettingsDraft {
        final int soundIndex;
        final boolean taskbarFlash;
        final String customOggPath;

        SettingsDraft(int soundIndex, boolean taskbarFlash, String customOggPath) {
            this.soundIndex = soundIndex;
            this.taskbarFlash = taskbarFlash;
            this.customOggPath = customOggPath == null ? "" : customOggPath;
        }

        SettingsDraft copy() {
            return new SettingsDraft(soundIndex, taskbarFlash, customOggPath);
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof SettingsDraft that)) return false;
            return soundIndex == that.soundIndex && taskbarFlash == that.taskbarFlash
                    && customOggPath.equals(that.customOggPath);
        }

        @Override public int hashCode() {
            return java.util.Objects.hash(soundIndex, taskbarFlash, customOggPath);
        }
    }

    private void registerStartGameListener(ExtensionContext context) {
        EventOwner owner = new EventOwner(context);
        context.own(owner);

        Function2<StartGameEvent, Continuation<? super Unit>, Object> callback = (event, continuation) -> {
            context.log("GameStartAlert 1.2.4: StartGameEvent received.");

            // Keep the native Windows reminder isolated: a taskbar failure must not suppress audio.
            if (isWindows() && readBoolean(KEY_FLASH, true)) {
                try {
                    WindowsTaskbarAlert.flashCurrentProcessWindow();
                } catch (Throwable error) {
                    context.log("GameStartAlert 1.2.4: taskbar reminder failed; audio will still be attempted.", error);
                }
            }

            try {
                audio.play(readInt(KEY_SOUND, 1), readString(KEY_CUSTOM, ""), context, "start-game-event");
            } catch (Throwable error) {
                context.log("GameStartAlert 1.2.4: audio handler failed.", error);
            }
            return Unit.INSTANCE;
        };

        GlobalEventChannel.Companion.subscribeGlobalAlways(
                StartGameEvent.class,
                owner,
                EmptyCoroutineContext.INSTANCE,
                EventPriority.NORMAL,
                callback);
    }

    private synchronized void loadConfig() {
        try {
            Files.createDirectories(configFile.getParent());
            if (Files.exists(configFile)) {
                try (var input = Files.newInputStream(configFile)) {
                    config.load(input);
                }
            }
        } catch (IOException error) {
            context.log("GameStartAlert 1.2.4: could not load settings.", error);
        }
        config.putIfAbsent(KEY_SOUND, "1");
        config.putIfAbsent(KEY_FLASH, "true");
        config.putIfAbsent(KEY_CUSTOM, "");
    }

    private synchronized String readString(String key, String fallback) {
        return config.getProperty(key, fallback);
    }

    private synchronized int readInt(String key, int fallback) {
        try {
            return Integer.parseInt(config.getProperty(key, Integer.toString(fallback)));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private synchronized boolean readBoolean(String key, boolean fallback) {
        String value = config.getProperty(key);
        if (value == null) return fallback;
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        return fallback;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("windows");
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
