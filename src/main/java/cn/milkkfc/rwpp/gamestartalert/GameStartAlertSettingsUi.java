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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Compose UI hosted by RWPP's public SettingsSections API. */
final class GameStartAlertSettingsUi implements Function2<Composer, Integer, Unit> {
    private static final List<String> SOUND_OPTIONS = Arrays.asList(GameStartAlertExtension.SOUND_OPTIONS);

    private final GameStartAlertExtension extension;
    private final MutableState<GameStartAlertExtension.SettingsDraft> draftState;
    private final MutableState<String> statusState = SnapshotStateKt.mutableStateOf("准备就绪。", SnapshotStateKt.structuralEqualityPolicy());
    private final Function3<ColumnScope, Composer, Integer, Unit> rows = this::renderRows;

    GameStartAlertSettingsUi(GameStartAlertExtension extension) {
        this.extension = extension;
        this.draftState = SnapshotStateKt.mutableStateOf(
                extension.getSettingsDraft(), SnapshotStateKt.structuralEqualityPolicy());
    }

    void setDraft(GameStartAlertExtension.SettingsDraft draft) {
        if (draft != null) draftState.setValue(draft.copy());
    }

    void setStatus(String status) {
        statusState.setValue(status == null ? "" : status);
    }

    @Override
    public Unit invoke(Composer composer, Integer changed) {
        AeroSettingsKt.AeroSettingGroup(
                "游戏开始提示器",
                "在游戏开始时闪烁任务栏并播放提示音。支持试听、浏览 OGG 文件和随机音库。",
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
        Function1<Integer, Boolean> soundItemEnabled = index -> Boolean.TRUE;
        AeroSettingsKt.AeroSettingDropDown(
                "游戏开始提示音",
                SOUND_OPTIONS,
                draft.soundIndex,
                soundSelected,
                modifier,
                true,
                soundItemEnabled,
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
        AeroSettingsKt.AeroSettingTextField(
                "单个自定义 OGG 文件路径",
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

        AeroButtons.render(
                "试听当前提示音",
                draft.soundIndex == 8 ? "随机模式将从音库中抽取一个文件试听。" : "试听当前下拉菜单选择的提示音。",
                draft.soundIndex != 0,
                () -> {
                    extension.previewCurrentSound();
                    return Unit.INSTANCE;
                },
                composer);

        if (draft.soundIndex == 8) {
            List<String> files = draft.randomOggFiles;
            List<String> labels = new ArrayList<>();
            for (int i = 0; i < files.size(); i++) {
                labels.add((i + 1) + ". " + GameStartAlertExtension.displayName(files.get(i)));
            }
            if (labels.isEmpty()) labels.add("（音库为空，请添加 OGG 文件）");

            Function2<Integer, String, Unit> selectedFile = (index, label) -> {
                if (index != null && !files.isEmpty()) {
                    extension.updateDraftSelectedRandomFile(index);
                    draftState.setValue(extension.getSettingsDraft());
                }
                return Unit.INSTANCE;
            };
            Function1<Integer, Boolean> fileItemEnabled = index -> !files.isEmpty();
            AeroSettingsKt.AeroSettingDropDown(
                    "随机音库文件（选择后可试听或移除）",
                    labels,
                    files.isEmpty() ? 0 : Math.min(draft.selectedRandomFileIndex, files.size() - 1),
                    selectedFile,
                    modifier,
                    true,
                    fileItemEnabled,
                    composer,
                    0,
                    0);

            AeroButtons.render(
                    "添加 OGG 到随机音库",
                    "通过 RWPP 官方文件选择器添加；文件会复制到拓展自己的数据目录。",
                    true,
                    () -> {
                        extension.browseOggFile(true);
                        return Unit.INSTANCE;
                    },
                    composer);
            AeroButtons.render(
                    "试听选中的 OGG",
                    "只试听上方下拉菜单中选中的文件，不影响游戏开始时的随机选择。",
                    !files.isEmpty(),
                    () -> {
                        extension.previewSelectedRandomSound();
                        return Unit.INSTANCE;
                    },
                    composer);
            AeroButtons.render(
                    "从随机音库移除选中项",
                    "只从列表中移除；已复制到拓展数据目录的文件不会被删除。",
                    !files.isEmpty(),
                    () -> {
                        extension.removeSelectedRandomSound();
                        draftState.setValue(extension.getSettingsDraft());
                        return Unit.INSTANCE;
                    },
                    composer);
        } else {
            AeroButtons.render(
                    "浏览并使用 OGG 文件",
                    "通过 RWPP 官方文件选择器选择文件，并自动填写上方路径。",
                    draft.soundIndex == 7,
                    () -> {
                        extension.browseOggFile(false);
                        return Unit.INSTANCE;
                    },
                    composer);
        }

        AeroSettingsKt.AeroSettingRow(
                "文件状态",
                modifier,
                statusState.getValue(),
                (statusComposer, statusFlags) -> Unit.INSTANCE,
                composer,
                0,
                0);

        return Unit.INSTANCE;
    }
}
