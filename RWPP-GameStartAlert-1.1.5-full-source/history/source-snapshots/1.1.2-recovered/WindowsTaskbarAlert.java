package cn.milkkfc.rwpp.gamestartalert;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.ptr.IntByReference;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Win32 taskbar attention request, with a standalone diagnostic log. */
final class WindowsTaskbarAlert {
    // Flash both caption and taskbar button; continue until the window becomes foreground.
    private static final int FLASHW_ALL = 3;
    private static final int FLASHW_TIMERNOFG = 12;
    private static final int GW_OWNER = 4;
    private static final int MAX_TITLE = 512;
    private static final int MAX_CLASS = 256;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    private interface User32 extends Library {
        boolean EnumWindows(EnumWindowsProc callback, Pointer data);
        int GetWindowThreadProcessId(Pointer hwnd, IntByReference processId);
        boolean IsWindowVisible(Pointer hwnd);
        Pointer GetWindow(Pointer hwnd, int command);
        int GetWindowTextW(Pointer hwnd, char[] text, int maxCount);
        int GetClassNameW(Pointer hwnd, char[] className, int maxCount);
        boolean FlashWindowEx(FlashInfo info);
        boolean FlashWindow(Pointer hwnd, boolean invert);
        Pointer GetForegroundWindow();
        boolean IsWindow(Pointer hwnd);
    }

    private interface EnumWindowsProc extends com.sun.jna.Callback {
        boolean callback(Pointer hwnd, Pointer data);
    }

    @Structure.FieldOrder({"hwnd", "cbSize", "dwFlags", "uCount", "dwTimeout"})
    public static class FlashInfo extends Structure {
        public Pointer hwnd;
        public int cbSize;
        public int dwFlags;
        public int uCount;
        public int dwTimeout;
    }

    private WindowsTaskbarAlert() {}

    static void flashCurrentProcessWindow() {
        String os = System.getProperty("os.name", "");
        debug("Begin taskbar flash; OS=" + os + "; pid=" + ProcessHandle.current().pid());
        if (!os.toLowerCase().contains("windows")) {
            debug("Skip: not Windows.");
            return;
        }

        try {
            User32 user32 = Native.load("user32", User32.class);
            int pid = (int) ProcessHandle.current().pid();
            final Pointer[] target = new Pointer[1];
            final String[] targetTitle = new String[1];
            final String[] targetClass = new String[1];
            final int[] candidates = new int[1];

            user32.EnumWindows((hwnd, data) -> {
                IntByReference ownerPid = new IntByReference();
                user32.GetWindowThreadProcessId(hwnd, ownerPid);
                if (ownerPid.getValue() != pid) return true;

                boolean visible = user32.IsWindowVisible(hwnd);
                Pointer owner = user32.GetWindow(hwnd, GW_OWNER);
                char[] titleBuffer = new char[MAX_TITLE];
                char[] classBuffer = new char[MAX_CLASS];
                user32.GetWindowTextW(hwnd, titleBuffer, titleBuffer.length);
                user32.GetClassNameW(hwnd, classBuffer, classBuffer.length);
                String title = Native.toString(titleBuffer);
                String className = Native.toString(classBuffer);
                candidates[0]++;
                debug("Window candidate hwnd=" + hwnd + "; visible=" + visible
                        + "; owner=" + (owner == null ? "null" : owner)
                        + "; title=[" + title + "]; class=[" + className + "]");

                // Prefer visible, unowned top-level windows; require a title if possible.
                if (visible && owner == null && !title.trim().isEmpty()) {
                    target[0] = hwnd;
                    targetTitle[0] = title;
                    targetClass[0] = className;
                    return false;
                }
                return true;
            }, null);

            if (target[0] == null) {
                debug("No visible, unowned, titled window found. Same-process windows enumerated=" + candidates[0]);
                return;
            }

            FlashInfo info = new FlashInfo();
            info.hwnd = target[0];
            info.cbSize = info.size();
            info.dwFlags = FLASHW_ALL | FLASHW_TIMERNOFG;
            info.uCount = 0;
            info.dwTimeout = 0;
            info.write();

            Pointer foreground = user32.GetForegroundWindow();
            boolean isForeground = target[0].equals(foreground);
            boolean validWindow = user32.IsWindow(target[0]);
            debug("Target status: IsWindow=" + validWindow + "; isForeground=" + isForeground
                    + "; foregroundHwnd=" + foreground);
            debug("Calling FlashWindowEx hwnd=" + target[0] + "; title=[" + targetTitle[0]
                    + "]; class=[" + targetClass[0] + "]; cbSize=" + info.cbSize
                    + "; dwFlags=" + info.dwFlags + " (FLASHW_ALL|FLASHW_TIMERNOFG); uCount=" + info.uCount
                    + "; dwTimeout=" + info.dwTimeout);
            boolean previousState = user32.FlashWindowEx(info);
            debug("FlashWindowEx returned=" + previousState
                    + " (Win32 return indicates prior flash/foreground state; not a success code).");

            // Secondary compatibility attempt: invert the window's attention state once.
            // This can help on environments where FlashWindowEx's sustained request is not visibly rendered.
            boolean flashWindowResult = user32.FlashWindow(target[0], true);
            debug("Fallback FlashWindow(hwnd, TRUE) returned=" + flashWindowResult
                    + " (prior active visual state; not a success code).");
        } catch (Throwable t) {
            debug("Exception during taskbar flash: " + t);
            for (StackTraceElement element : t.getStackTrace()) debug("  at " + element);
        }
    }

    private static synchronized void debug(String message) {
        String line = "[" + LocalDateTime.now().format(TIME) + "] " + message + System.lineSeparator();
        try {
            Path file = Path.of(System.getProperty("user.home"), "GameStartAlert-debug.txt");
            Files.writeString(file, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            System.err.print("GameStartAlert debug log write failed: " + line);
        }
    }
}
