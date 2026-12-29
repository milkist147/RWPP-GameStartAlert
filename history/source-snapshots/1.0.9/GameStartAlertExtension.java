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
import io.github.rwpp.api.ui.navigation.SettingsSection;
import io.github.rwpp.api.ui.navigation.SettingsSections;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;
import kotlin.jvm.functions.Function3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/**
 * RWPP 2.2.2 game-start alert.
 * Its custom SettingsSection is registered under rwpp-client and rendered there
 * by ClientSettingsSectionPatch through RWML's ClassFilePatch mechanism.
 */
public final class GameStartAlertExtension implements Extension {
    private static final String[] SOUND_OPTIONS = {
            "关闭提示音", "清脆双音", "军事通讯音", "科幻电子音", "战斗警报音", "声呐提示音", "副官语音（Windows语音）", "自定义 WAV 文件"
    };

    private static final String KEY_SOUND = "soundIndex";
    private static final String KEY_FLASH = "taskbarFlash";
    private static final String KEY_CUSTOM = "customWavPath";

    private Path configFile;
    private final Properties config = new Properties();
    private ExtensionContext context;
    // Compose-observable selected value: changing this invalidates the dropdown
    // composition so its label updates immediately instead of waiting for reopen.
    private MutableState<Integer> soundIndexState;

    @Override
    public void onLoad(ExtensionContext context) {
        this.context = context;
        configFile = context.dataDirectory().resolve("settings.properties");
        loadConfig(context);
        soundIndexState = SnapshotStateKt.mutableStateOf(
                clamp(readInt(KEY_SOUND, 1), 0, SOUND_OPTIONS.length - 1),
                SnapshotStateKt.structuralEqualityPolicy()
        );

        registerClientSettings(context);

        EventOwner owner = new EventOwner(context);
        context.own(owner);
        Function2<StartGameEvent, Continuation<? super Unit>, Object> callback = (event, continuation) -> {
            context.log("GameStartAlert 1.0.9: StartGameEvent received.");
            if (readBoolean(KEY_FLASH, true)) {
                WindowsTaskbarAlert.flashCurrentProcessWindow();
            }
            SoundPlayer.play(readInt(KEY_SOUND, 1), config.getProperty(KEY_CUSTOM, ""), context);
            return Unit.INSTANCE;
        };
        GlobalEventChannel.Companion.subscribeGlobalAlways(
                StartGameEvent.class, owner, EmptyCoroutineContext.INSTANCE, EventPriority.NORMAL, callback
        );
        context.log("GameStartAlert 1.0.9 loaded; settings registered in Settings -> Client (rwpp-client).");
    }

    private void registerClientSettings(ExtensionContext context) {
        Function2<Composer, Integer, Unit> content = this::renderClientSettings;
        SettingsSection section = new SettingsSection(
                "rwpp-game-start-alert-client",
                "rwpp-client",
                700,
                (Function0<Unit>) () -> Unit.INSTANCE,
                (Function0<Boolean>) () -> false,
                (Function0<Unit>) () -> Unit.INSTANCE,
                (Function0<Unit>) () -> Unit.INSTANCE,
                content
        );
        context.own(SettingsSections.INSTANCE.register(section));
    }

    /** Composable content for the native RWPP client settings page. */
    private Unit renderClientSettings(Composer composer, Integer changed) {
        Function3<ColumnScope, Composer, Integer, Unit> controls = (column, currentComposer, flags) -> {
            AeroSettingsKt.AeroSettingDropDown(
                    "游戏开始提示音",
                    List.of(SOUND_OPTIONS),
                    clamp(soundIndexState.getValue(), 0, SOUND_OPTIONS.length - 1),
                    (selectedIndex, selectedLabel) -> {
                        int nextIndex = clamp(selectedIndex, 0, SOUND_OPTIONS.length - 1);
                        soundIndexState.setValue(nextIndex);
                        write(KEY_SOUND, Integer.toString(nextIndex));
                        return Unit.INSTANCE;
                    },
                    Modifier.Companion,
                    true, // enabled: false makes the entire dropdown appear grey and non-interactive.
                    (Function1<Integer, Boolean>) index -> true,
                    currentComposer,
                    0,
                    0
            );

            AeroSettingsKt.AeroSettingToggle(
                    "任务栏闪黄提醒",
                    readBoolean(KEY_FLASH, true),
                    Modifier.Companion,
                    "游戏开始时让任务栏按钮闪烁提醒。",
                    value -> {
                        write(KEY_FLASH, Boolean.toString(value));
                        return Unit.INSTANCE;
                    },
                    currentComposer,
                    0,
                    0
            );

            AeroSettingsKt.AeroSettingTextField(
                    "自定义 WAV 文件路径（选择自定义声音时使用）",
                    config.getProperty(KEY_CUSTOM, ""),
                    Modifier.Companion,
                    false,
                    false,
                    Integer.MAX_VALUE,
                    null,
                    value -> {
                        write(KEY_CUSTOM, value == null ? "" : value.trim());
                        return Unit.INSTANCE;
                    },
                    currentComposer,
                    0,
                    0
            );

            // This is an action switch rather than a saved option: enabling it
            // previews the selected sound and does not modify persisted config.
            AeroSettingsKt.AeroSettingToggle(
                    "试听当前提示音",
                    false,
                    Modifier.Companion,
                    "切换此开关即可试听当前选择的提示音。",
                    value -> {
                        if (Boolean.TRUE.equals(value)) {
                            SoundPlayer.play(readInt(KEY_SOUND, 1), config.getProperty(KEY_CUSTOM, ""), context);
                        }
                        return Unit.INSTANCE;
                    },
                    currentComposer,
                    0,
                    0
            );
            return Unit.INSTANCE;
        };

        AeroSettingsKt.AeroSettingGroup(
                "游戏开始提示器",
                "声音与提醒",
                controls,
                composer,
                0,
                0
        );
        return Unit.INSTANCE;
    }

    private synchronized void loadConfig(ExtensionContext context) {
        try {
            Files.createDirectories(configFile.getParent());
            if (Files.exists(configFile)) {
                try (var in = Files.newInputStream(configFile)) {
                    config.load(in);
                }
            }
        } catch (IOException e) {
            context.log("GameStartAlert: could not load settings.", e);
        }
        config.putIfAbsent(KEY_SOUND, "1");
        config.putIfAbsent(KEY_FLASH, "true");
        config.putIfAbsent(KEY_CUSTOM, "");
    }

    private synchronized int readInt(String key, int fallback) {
        try {
            return Integer.parseInt(config.getProperty(key, Integer.toString(fallback)));
        } catch (NumberFormatException e) {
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
            try (var out = Files.newOutputStream(configFile)) {
                config.store(out, "RWPP Game Start Alert settings");
            }
        } catch (IOException e) {
            if (context != null) context.log("GameStartAlert: could not save setting " + key, e);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
