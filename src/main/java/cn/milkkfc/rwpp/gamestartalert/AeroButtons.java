package cn.milkkfc.rwpp.gamestartalert;

import androidx.compose.runtime.Composer;
import androidx.compose.ui.Modifier;
import io.github.rwpp.api.game.audio.GameSound;
import io.github.rwpp.api.ui.aero.AeroSciFiThemeKt;
import io.github.rwpp.api.ui.aero.AeroSettingsKt;
import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Calls RWPP's public AeroButton API from Java. */
final class AeroButtons {
    /*
     * AeroButton is a public Kotlin API. Its JVM name is mangled because one of its
     * parameters is Compose's packed Color value class, so Java source cannot name
     * the method directly. Lookup is restricted to the public static method and its
     * exact 2.3.1 descriptor; no private member or RWPP implementation state is read.
     */
    private static final MethodHandle PUBLIC_AERO_BUTTON = findPublicButton();

    private AeroButtons() {}

    static void render(String label, String subText, boolean enabled,
                       Function0<Unit> onClick, Composer composer) {
        if (PUBLIC_AERO_BUTTON != null) {
            try {
                PUBLIC_AERO_BUTTON.invokeExact(
                        label,
                        onClick,
                        (Modifier) Modifier.Companion,
                        false,
                        0L,
                        (GameSound) null,
                        subText,
                        enabled,
                        composer,
                        0,
                        48);
                return;
            } catch (Throwable error) {
                throw new IllegalStateException("Could not invoke RWPP's public AeroButton API.", error);
            }
        }

        // Defensive fallback for a host that changes the Kotlin-mangled JVM name.
        // It remains an official AeroSettings API and still invokes the same action.
        Function1<Boolean, Unit> action = checked -> {
            if (Boolean.TRUE.equals(checked) && onClick != null) onClick.invoke();
            return Unit.INSTANCE;
        };
        AeroSettingsKt.AeroSettingToggle(
                label + "（备用操作开关）",
                false,
                Modifier.Companion,
                subText,
                action,
                composer,
                0,
                0);
    }

    private static MethodHandle findPublicButton() {
        try {
            MethodType signature = MethodType.methodType(
                    void.class,
                    String.class,
                    Function0.class,
                    Modifier.class,
                    boolean.class,
                    long.class,
                    GameSound.class,
                    String.class,
                    boolean.class,
                    Composer.class,
                    int.class,
                    int.class);
            return MethodHandles.lookup().findStatic(
                    AeroSciFiThemeKt.class,
                    "AeroButton-NpZTi58",
                    signature);
        } catch (ReflectiveOperationException unavailable) {
            return null;
        }
    }
}
