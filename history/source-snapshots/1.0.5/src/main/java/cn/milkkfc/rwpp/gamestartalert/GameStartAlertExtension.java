package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.Extension;
import io.github.rwml.api.ExtensionContext;
import io.github.rwpp.api.event.EventOwner;
import io.github.rwpp.api.event.EventPriority;
import io.github.rwpp.api.event.GlobalEventChannel;
import io.github.rwpp.api.event.events.StartGameEvent;
import io.github.rwpp.api.extension.ExtensionSetting;
import io.github.rwpp.api.extension.ExtensionSettings;
import io.github.rwpp.api.ui.navigation.SettingsSection;
import io.github.rwpp.api.ui.navigation.SettingsSections;
import io.github.rwpp.api.ui.aero.AeroSettingsKt;
import androidx.compose.runtime.Composer;
import androidx.compose.ui.Modifier;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function2;

import java.awt.Toolkit;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** RWPP 2.2.0 extension: configurable game-start alert. */
public final class GameStartAlertExtension implements Extension {
    private static final String[] SOUND_OPTIONS = {
            "关闭提示音", "清脆双音", "军事通讯音", "科幻电子音", "战斗警报音", "声呐提示音", "副官语音（Windows语音）", "自定义 WAV 文件"
    };
    private static final String KEY_SOUND = "soundIndex";
    private static final String KEY_FLASH = "taskbarFlash";
    private static final String KEY_CUSTOM = "customWavPath";

    private Path configFile;
    private final Properties config = new Properties();

    @Override
    public void onLoad(ExtensionContext context) {
        configFile = context.dataDirectory().resolve("settings.properties");
        loadConfig(context);

        // Move the sound selector into RWPP's Settings -> Client category.
        Function2<Composer, Integer, Unit> clientSettingsContent = (composer, changed) -> {
            AeroSettingsKt.AeroSettingDropDown(
                    "游戏开始提示音", List.of(SOUND_OPTIONS), readInt(KEY_SOUND, 1),
                    (selectedIndex, selectedLabel) -> {
                        write(KEY_SOUND, Integer.toString(clamp(selectedIndex, 0, SOUND_OPTIONS.length - 1)), context);
                        return Unit.INSTANCE;
                    },
                    (Modifier) null, false, (Function1<Integer, Boolean>) (index -> true), composer, 0, 0
            );
            return Unit.INSTANCE;
        };
        SettingsSection clientSection = new SettingsSection(
                "rwpp-game-start-alert-client", "client", 700,
                (Function0<Unit>) (() -> Unit.INSTANCE),
                (Function0<Boolean>) (() -> false),
                (Function0<Unit>) (() -> Unit.INSTANCE),
                (Function0<Unit>) (() -> Unit.INSTANCE),
                clientSettingsContent
        );
        context.own(SettingsSections.INSTANCE.register(clientSection));
        ExtensionSetting.Toggle flashToggle = new ExtensionSetting.Toggle(
                "任务栏闪黄提醒",
                () -> readBoolean(KEY_FLASH, true),
                value -> { write(KEY_FLASH, Boolean.toString(value), context); return Unit.INSTANCE; }
        );
        ExtensionSetting.Text customWav = new ExtensionSetting.Text(
                "自定义 WAV 文件路径（选择自定义声音时使用）",
                () -> config.getProperty(KEY_CUSTOM, ""),
                value -> { write(KEY_CUSTOM, value == null ? "" : value.trim(), context); return Unit.INSTANCE; }
        );
        // A toggle that immediately resets itself acts as a preview action in the current settings API.
        ExtensionSetting.Toggle previewToggle = new ExtensionSetting.Toggle(
                "试听当前提示音（勾选后自动触发）",
                () -> false,
                value -> {
                    if (Boolean.TRUE.equals(value)) SoundPlayer.play(readInt(KEY_SOUND, 1), config.getProperty(KEY_CUSTOM, ""), context);
                    return Unit.INSTANCE;
                }
        );
        context.own(ExtensionSettings.INSTANCE.register(context, List.of(flashToggle, customWav, previewToggle)));

        EventOwner owner = new EventOwner(context);
        context.own(owner);
        Function2<StartGameEvent, Continuation<? super Unit>, Object> callback = (event, continuation) -> {
            context.log("GameStartAlert 1.0.5: StartGameEvent received.");
            if (readBoolean(KEY_FLASH, true)) WindowsTaskbarAlert.flashCurrentProcessWindow();
            SoundPlayer.play(readInt(KEY_SOUND, 1), config.getProperty(KEY_CUSTOM, ""), context);
            return Unit.INSTANCE;
        };
        GlobalEventChannel.Companion.subscribeGlobalAlways(
                StartGameEvent.class, owner, EmptyCoroutineContext.INSTANCE, EventPriority.NORMAL, callback
        );
        context.log("GameStartAlert 1.0.5 loaded; sound selector registered in settings category client; waiting for StartGameEvent.");
    }

    private synchronized void loadConfig(ExtensionContext context) {
        try {
            Files.createDirectories(configFile.getParent());
            if (Files.exists(configFile)) try (var in = Files.newInputStream(configFile)) { config.load(in); }
        } catch (IOException e) { context.log("GameStartAlert: could not load settings.", e); }
        config.putIfAbsent(KEY_SOUND, "1");
        config.putIfAbsent(KEY_FLASH, "true");
        config.putIfAbsent(KEY_CUSTOM, "");
    }

    private synchronized int readInt(String key, int fallback) {
        try { return Integer.parseInt(config.getProperty(key, Integer.toString(fallback))); }
        catch (NumberFormatException e) { return fallback; }
    }

    private synchronized boolean readBoolean(String key, boolean fallback) {
        return Boolean.parseBoolean(config.getProperty(key, Boolean.toString(fallback)));
    }

    private synchronized void write(String key, String value, ExtensionContext context) {
        config.setProperty(key, value);
        try {
            Files.createDirectories(configFile.getParent());
            try (var out = Files.newOutputStream(configFile)) { config.store(out, "RWPP Game Start Alert settings"); }
        } catch (IOException e) { context.log("GameStartAlert: could not save setting " + key, e); }
    }

    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
}
