package cn.milkkfc.rwpp.gamestartalert;

import androidx.compose.foundation.layout.ColumnScope;
import androidx.compose.runtime.Composer;
import androidx.compose.runtime.MutableState;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.ui.Modifier;
import io.github.rwpp.api.ui.aero.AeroSettingsKt;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;
import kotlin.jvm.functions.Function3;

import java.util.Arrays;
import java.util.List;

/**
 * Compose content for the public RWPP SettingsSections API.
 *
 * This class deliberately calls only public RWPP Aero settings composables. It does not
 * patch SettingsScreen, inspect private UI implementation details, or use reflection.
 * The RWPP API exposes SettingsSection.content as Function2<Composer, Int, Unit>, so this
 * Java implementation supplies that public callback shape directly.
 */
final class GameStartAlertSettingsUi implements Function2<Composer, Integer, Unit> {
    private static final List<String> SOUND_OPTIONS = Arrays.asList(GameStartAlertExtension.SOUND_OPTIONS);

    private final GameStartAlertExtension extension;
    /** Compose-observable draft. Replacing the immutable value schedules a recomposition. */
    private final MutableState<GameStartAlertExtension.SettingsDraft> draftState;
    private final Function3<ColumnScope, Composer, Integer, Unit> rows = this::renderRows;

    GameStartAlertSettingsUi(GameStartAlertExtension extension) {
        this.extension = extension;
        this.draftState = SnapshotStateKt.mutableStateOf(
                extension.getSettingsDraft(), SnapshotStateKt.structuralEqualityPolicy());
    }

    /** Synchronize the Compose snapshot when a settings edit session is captured/discarded. */
    void setDraft(GameStartAlertExtension.SettingsDraft draft) {
        if (draft != null) draftState.setValue(draft.copy());
    }

    @Override
    public Unit invoke(Composer composer, Integer changed) {
        AeroSettingsKt.AeroSettingGroup(
                "游戏开始提示器",
                "在游戏开始时触发Windows任务栏图标闪烁提示，并播放一段提示音。提示音可以自定义",
                rows,
                composer,
                changed == null ? 0 : changed,
                0);
        return Unit.INSTANCE;
    }

    private Unit renderRows(ColumnScope columnScope, Composer composer, Integer changed) {
        GameStartAlertExtension.SettingsDraft draft = draftState.getValue();
        Modifier modifier = Modifier.Companion;

        Function2<Integer, String, Unit> soundSelected = (index, label) -> {
            if (index != null) {
                extension.updateDraftSound(index);
                draftState.setValue(extension.getSettingsDraft());
            }
            return Unit.INSTANCE;
        };
        // RWPP AeroSettingDropDown requires a non-null isItemEnabled callback.
        // Every sound mode is available, so explicitly mark every option as enabled.
        Function1<Integer, Boolean> isItemEnabled = index -> Boolean.TRUE;
        AeroSettingsKt.AeroSettingDropDown(
                "游戏开始提示音",
                SOUND_OPTIONS,
                draft.soundIndex,
                soundSelected,
                modifier,
                true,
                isItemEnabled,
                composer,
                0,
                0);

        Function1<Boolean, Unit> flashChanged = enabled -> {
            extension.updateDraftTaskbarFlash(Boolean.TRUE.equals(enabled));
            draftState.setValue(extension.getSettingsDraft());
            return Unit.INSTANCE;
        };
        AeroSettingsKt.AeroSettingToggle(
                "游戏开始时闪烁任务栏",
                draft.taskbarFlash,
                modifier,
                "仅在 Windows 桌面端生效。",
                flashChanged,
                composer,
                0,
                0);

        Function1<String, Unit> pathChanged = value -> {
            extension.updateDraftCustomOggPath(value);
            draftState.setValue(extension.getSettingsDraft());
            return Unit.INSTANCE;
        };
        // RWPP 2.3.1 exposes an enabled overload. Pass true explicitly so the
        // official setting text field remains editable without bypassing its API.
        AeroSettingsKt.AeroSettingTextField(
                "自定义 OGG 文件路径",
                draft.customOggPath,
                true,
                modifier,
                false,
                false,
                Integer.MAX_VALUE,
                null,
                pathChanged,
                composer,
                0,
                0);

        return Unit.INSTANCE;
    }
}
