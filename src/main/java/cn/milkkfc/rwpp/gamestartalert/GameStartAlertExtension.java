package cn.milkkfc.rwpp.gamestartalert;

import androidx.compose.foundation.layout.ColumnScope;
import androidx.compose.runtime.Composer;
import androidx.compose.runtime.MutableState;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.ui.Modifier;
import io.github.rwml.api.Extension;
import io.github.rwml.api.ExtensionContext;
import io.github.rwpp.api.event.EventOwner;
import io.github.rwpp.api.event.EventPriority;
import io.github.rwpp.api.event.GlobalEventChannel;
import io.github.rwpp.api.event.events.StartGameEvent;
import io.github.rwpp.api.ui.aero.AeroSettingsKt;
import io.github.rwpp.api.ui.core.ExtensionFileBridge;
import io.github.rwpp.api.ui.navigation.SettingsSection;
import io.github.rwpp.api.ui.navigation.SettingsSections;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;
import kotlin.jvm.functions.Function3;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioSystem;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Full source for the current client-settings extension.
 * The legacy config key customWavPath is intentionally retained so that users
 * upgrading from older builds keep their previously selected file path.
 */
public final class GameStartAlertExtension implements Extension {
    private static final String[] SOUND_OPTIONS = {
            "关闭提示音", "清脆双音", "军事通讯音", "科幻电子音", "战斗警报音", "声呐提示音",
            "副官语音（Windows语音）", "自定义 OGG 文件"
    };

    private static final String KEY_SOUND = "soundIndex";
    private static final String KEY_FLASH = "taskbarFlash";
    private static final String KEY_CUSTOM = "customWavPath"; // preserve pre-OGG settings

    private Path configFile;
    private final Properties config = new Properties();
    private ExtensionContext context;
    private MutableState<Integer> soundIndexState;
    private MutableState<String> customOggPathState;
    private MutableState<String> customOggStatusState;

    @Override
    public void onLoad(ExtensionContext context) {
        this.context = context;
        configFile = context.dataDirectory().resolve("settings.properties");
        loadConfig(context);
        soundIndexState = SnapshotStateKt.mutableStateOf(
                clamp(readInt(KEY_SOUND, 1), 0, SOUND_OPTIONS.length - 1),
                SnapshotStateKt.structuralEqualityPolicy());
        customOggPathState = SnapshotStateKt.mutableStateOf(
                config.getProperty(KEY_CUSTOM, ""), SnapshotStateKt.structuralEqualityPolicy());
        customOggStatusState = SnapshotStateKt.mutableStateOf(
                "可选择 OGG 文件，或直接输入文件路径。", SnapshotStateKt.structuralEqualityPolicy());

        registerClientSettings(context);
        AudioDiagnosticLogger.logStartup(context);

        EventOwner owner = new EventOwner(context);
        context.own(owner);
        Function2<StartGameEvent, Continuation<? super Unit>, Object> callback = (event, continuation) -> {
            context.log("GameStartAlert 1.1.5: StartGameEvent received.");
            if (readBoolean(KEY_FLASH, true)) {
                WindowsTaskbarAlert.flashCurrentProcessWindow();
            }
            SoundPlayer.play(readInt(KEY_SOUND, 1), config.getProperty(KEY_CUSTOM, ""),
                    context, "game-start-event");
            return Unit.INSTANCE;
        };
        GlobalEventChannel.Companion.subscribeGlobalAlways(
                StartGameEvent.class, owner, EmptyCoroutineContext.INSTANCE, EventPriority.NORMAL, callback);
        context.log("GameStartAlert 1.1.5 loaded; settings registered in Settings -> Client (rwpp-client).");
    }

    private void registerClientSettings(ExtensionContext context) {
        Function2<Composer, Integer, Unit> content = this::renderClientSettings;
        SettingsSection section = new SettingsSection(
                "rwpp-game-start-alert-client", "rwpp-client", 700,
                (Function0<Unit>) () -> Unit.INSTANCE,
                (Function0<Boolean>) () -> false,
                (Function0<Unit>) () -> Unit.INSTANCE,
                (Function0<Unit>) () -> Unit.INSTANCE,
                content);
        context.own(SettingsSections.INSTANCE.register(section));
    }

    private Unit renderClientSettings(Composer composer, Integer changed) {
        Function3<ColumnScope, Composer, Integer, Unit> controls = (column, currentComposer, flags) -> {
            AeroSettingsKt.AeroSettingDropDown(
                    "游戏开始提示音", List.of(SOUND_OPTIONS),
                    clamp(soundIndexState.getValue(), 0, SOUND_OPTIONS.length - 1),
                    (selectedIndex, selectedLabel) -> {
                        int next = clamp(selectedIndex, 0, SOUND_OPTIONS.length - 1);
                        soundIndexState.setValue(next);
                        write(KEY_SOUND, Integer.toString(next));
                        return Unit.INSTANCE;
                    }, Modifier.Companion, true,
                    (Function1<Integer, Boolean>) index -> true,
                    currentComposer, 0, 0);

            AeroSettingsKt.AeroSettingToggle(
                    "任务栏闪黄提醒", readBoolean(KEY_FLASH, true), Modifier.Companion,
                    "游戏开始时让任务栏按钮闪烁提醒。",
                    value -> {
                        write(KEY_FLASH, Boolean.toString(Boolean.TRUE.equals(value)));
                        return Unit.INSTANCE;
                    }, currentComposer, 0, 0);

            Function2<Composer, Integer, Unit> chooserContent = (buttonComposer, buttonFlags) -> {
                AeroComposeCompat.renderButton("选择自定义 OGG 音频", "浏览文件",
                        () -> {
                            openCustomOggFileChooser();
                            return Unit.INSTANCE;
                        }, buttonComposer);
                return Unit.INSTANCE;
            };
            AeroSettingsKt.AeroSettingRow(
                    "自定义 OGG 文件", Modifier.Companion,
                    "选择文件后会自动填入路径。", chooserContent, currentComposer, 0, 0);

            Function2<Composer, Integer, Unit> pathEditor = (fieldComposer, fieldFlags) -> {
                AeroComposeCompat.renderEditableTextField(
                        customOggPathState.getValue(), value -> {
                            String next = value == null ? "" : value.trim();
                            customOggPathState.setValue(next);
                            write(KEY_CUSTOM, next);
                            customOggStatusState.setValue("路径已更新；试听时会再次验证文件。");
                            return Unit.INSTANCE;
                        },
                        "输入完整的 .ogg 文件路径", fieldComposer);
                return Unit.INSTANCE;
            };
            AeroSettingsKt.AeroSettingRow(
                    "自定义 OGG 文件路径", Modifier.Companion,
                    "支持绝对路径，也支持相对于游戏目录的路径。",
                    pathEditor, currentComposer, 0, 0);

            AeroSettingsKt.AeroSettingRow(
                    "文件状态", Modifier.Companion, customOggStatusState.getValue(),
                    (statusComposer, statusFlags) -> Unit.INSTANCE, currentComposer, 0, 0);

            AeroSettingsKt.AeroSettingToggle(
                    "试听当前提示音", false, Modifier.Companion,
                    "切换此开关即可试听当前选择的提示音。",
                    value -> {
                        if (Boolean.TRUE.equals(value)) {
                            SoundPlayer.play(readInt(KEY_SOUND, 1), config.getProperty(KEY_CUSTOM, ""),
                                    context, "settings-preview");
                        }
                        return Unit.INSTANCE;
                    }, currentComposer, 0, 0);
            return Unit.INSTANCE;
        };

        AeroSettingsKt.AeroSettingGroup("游戏开始提示器", "声音与提醒", controls, composer, 0, 0);
        return Unit.INSTANCE;
    }

    private void openCustomOggFileChooser() {
        try {
            Function1<Function1<? super File, Unit>, Unit> openDocument =
                    ExtensionFileBridge.INSTANCE.getOpenDocument();
            if (openDocument == null) {
                customOggStatusState.setValue("RWPP 文件选择器当前不可用，请手动输入路径。");
                context.log("GameStartAlert: ExtensionFileBridge.openDocument is unavailable.");
                return;
            }
            openDocument.invoke(this::onCustomOggFileSelected);
        } catch (Throwable error) {
            customOggStatusState.setValue("打开文件选择器失败，请查看游戏日志。");
            context.log("GameStartAlert: failed to open RWPP file chooser.", error);
        }
    }

    private Unit onCustomOggFileSelected(File file) {
        if (file == null) return Unit.INSTANCE;
        try {
            validateCustomOggFile(file);
            String selectedPath = file.getAbsolutePath();
            customOggPathState.setValue(selectedPath);
            write(KEY_CUSTOM, selectedPath);
            customOggStatusState.setValue("已选择：" + file.getName());
            context.log("GameStartAlert: selected custom OGG: " + selectedPath);
        } catch (Throwable error) {
            customOggStatusState.setValue("文件验证失败：请选择有效的 OGG/Vorbis 文件。");
            context.log("GameStartAlert: selected custom file is invalid: " + file, error);
        }
        return Unit.INSTANCE;
    }

    private static void validateCustomOggFile(File file) throws Exception {
        if (file == null || !file.isFile() || !file.canRead()) {
            throw new IOException("The selected file does not exist or cannot be read.");
        }
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".ogg")) {
            throw new IOException("The selected file does not have a .ogg extension.");
        }
        AudioFileFormat format = AudioSystem.getAudioFileFormat(file);
        if (!"OGG".equalsIgnoreCase(format.getType().toString())) {
            throw new IOException("The selected file is not recognized as an OGG/Vorbis audio file.");
        }
    }

    private synchronized void loadConfig(ExtensionContext context) {
        try {
            Files.createDirectories(configFile.getParent());
            if (Files.exists(configFile)) {
                try (var input = Files.newInputStream(configFile)) {
                    config.load(input);
                }
            }
        } catch (IOException error) {
            context.log("GameStartAlert: could not load settings.", error);
        }
        config.putIfAbsent(KEY_SOUND, "1");
        config.putIfAbsent(KEY_FLASH, "true");
        config.putIfAbsent(KEY_CUSTOM, "");
    }

    private synchronized int readInt(String key, int fallback) {
        try {
            return Integer.parseInt(config.getProperty(key, Integer.toString(fallback)));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private synchronized boolean readBoolean(String key, boolean fallback) {
        return Boolean.parseBoolean(config.getProperty(key, Boolean.toString(fallback)));
    }

    private synchronized void write(String key, String value) {
        config.setProperty(key, value);
        try {
            Files.createDirectories(configFile.getParent());
            try (var output = Files.newOutputStream(configFile)) {
                config.store(output, "RWPP Game Start Alert settings");
            }
        } catch (IOException error) {
            if (context != null) context.log("GameStartAlert: could not save setting " + key, error);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
