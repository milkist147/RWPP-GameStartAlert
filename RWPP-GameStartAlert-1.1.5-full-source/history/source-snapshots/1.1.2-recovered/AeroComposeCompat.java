package cn.milkkfc.rwpp.gamestartalert;

import androidx.compose.runtime.Composer;
import androidx.compose.ui.Modifier;
import androidx.compose.ui.focus.FocusState;
import androidx.compose.ui.text.input.VisualTransformation;
import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Small Java-to-Kotlin Compose bridge for RWPP 2.2.2.
 *
 * AeroSettingTextField in RWPP 2.2.2 delegates to AeroTextField with enabled=false.
 * AeroTextField is public, but its JVM name is Kotlin-mangled because it contains
 * inline value-class parameters. Reflection is therefore used to invoke that exact
 * public API without copying RWPP implementation code or bundling Compose classes.
 */
final class AeroComposeCompat {
    private static final Method AERO_TEXT_FIELD = findMethod(
            "io.github.rwpp.api.ui.aero.AeroSciFiThemeKt", "AeroTextField-1X8Ix1k", 22
    );
    private static final Method AERO_BUTTON = findMethod(
            "io.github.rwpp.api.ui.aero.AeroSciFiThemeKt", "AeroButton-NpZTi58", 11
    );
    private static final Object VISUAL_TRANSFORMATION_NONE = loadVisualTransformationNone();
    private static final Object KEYBOARD_TYPE_TEXT = loadKeyboardTypeText();

    private AeroComposeCompat() {}

    static void renderEditableTextField(
            String value,
            Function1<String, Unit> onValueChange,
            String placeholder,
            Composer composer
    ) {
        invokeComposable(AERO_TEXT_FIELD,
                value == null ? "" : value,
                onValueChange,
                placeholder,
                Modifier.Companion,
                true,               // enabled
                false,              // isDanger
                0L,                 // accentColor; default bit below uses RWPP theme color
                null,               // leadingIcon
                null,               // trailingIcon
                null,               // appendedContent
                Integer.MAX_VALUE,  // effectively unlimited path length
                false,              // typeInOnlyInteger
                false,              // typeInNumberOnly
                VISUAL_TRANSFORMATION_NONE,
                KEYBOARD_TYPE_TEXT,
                (Function1<String, String>) input -> input,
                null,               // FocusRequester
                (Function1<FocusState, Unit>) focusState -> Unit.INSTANCE, // required non-null onFocusChanged callback
                composer,
                0,                  // changed
                0,                  // changed1
                64                  // use default accentColor
        );
    }

    static void renderButton(
            String label,
            String subText,
            Function0<Unit> onClick,
            Composer composer
    ) {
        invokeComposable(AERO_BUTTON,
                label,
                onClick,
                Modifier.Companion,
                false,              // isDanger
                0L,                 // accentColor; use default theme color via mask
                null,               // clickSound; use RWPP's default select sound via mask
                subText,
                true,               // enabled
                composer,
                0,                  // changed
                48                  // default accentColor + default clickSound
        );
    }

    private static Method findMethod(String className, String methodName, int parameterCount) {
        try {
            Class<?> owner = Class.forName(className, true, AeroComposeCompat.class.getClassLoader());
            for (Method method : owner.getMethods()) {
                if (method.getName().equals(methodName) && method.getParameterCount() == parameterCount) {
                    return method;
                }
            }
            throw new NoSuchMethodException(className + "." + methodName + " with " + parameterCount + " parameters");
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static Object loadVisualTransformationNone() {
        try {
            Field companionField = VisualTransformation.class.getField("Companion");
            Object companion = companionField.get(null);
            return companion.getClass().getMethod("getNone").invoke(companion);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static Object loadKeyboardTypeText() {
        try {
            Class<?> keyboardTypeClass = Class.forName(
                    "androidx.compose.ui.text.input.KeyboardType", true, AeroComposeCompat.class.getClassLoader()
            );
            Object companion = keyboardTypeClass.getField("Companion").get(null);
            int rawValue = (Integer) companion.getClass().getMethod("getText-PjHm6EE").invoke(companion);
            return keyboardTypeClass.getMethod("box-impl", int.class).invoke(null, rawValue);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static void invokeComposable(Method method, Object... arguments) {
        try {
            method.invoke(null, arguments);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Cannot access RWPP Compose API method " + method.getName(), error);
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error fatal) throw fatal;
            throw new IllegalStateException("RWPP Compose API method failed: " + method.getName(), cause);
        }
    }
}
