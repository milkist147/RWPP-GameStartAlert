package cn.milkkfc.rwpp.gamestartalert;

import io.github.rwml.api.ExtensionContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Creates the voice prompt as a WAV file; actual playback is done later via RWPP GameSoundPool. */
final class VoiceWavePreparer {
    private final Path wavFile;
    private final ExtensionContext context;
    private final Consumer<String> status;
    private final AtomicBoolean started = new AtomicBoolean();

    VoiceWavePreparer(ExtensionContext context, Path wavFile, Consumer<String> status) {
        this.context = context;
        this.wavFile = wavFile;
        this.status = status;
    }

    void prepare() {
        if (!isWindows()) {
            status.accept("Windows 语音仅支持 Windows 系统。");
            return;
        }
        if (!started.compareAndSet(false, true)) return;
        Thread worker = new Thread(this::generate, "GameStartAlert-SAPI-Prepare");
        worker.setDaemon(true);
        worker.start();
    }

    private void generate() {
        try {
            Files.createDirectories(wavFile.getParent());
            Files.deleteIfExists(wavFile);
            String escaped = wavFile.toAbsolutePath().toString().replace("'", "''");
            String script = "$v=New-Object -ComObject SAPI.SpVoice; "
                    + "$s=New-Object -ComObject SAPI.SpFileStream; "
                    + "$s.Open('" + escaped + "',3); $v.AudioOutputStream=$s; "
                    + "[void]$v.Speak('指挥官，战斗已经开始！'); $s.Close()";
            Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-ExecutionPolicy", "Bypass", "-Command", script)
                    .redirectErrorStream(true)
                    .start();
            Thread drain = new Thread(() -> {
                try (var input = process.getInputStream()) {
                    input.transferTo(java.io.OutputStream.nullOutputStream());
                } catch (IOException ignored) {}
            }, "GameStartAlert-SAPI-Output");
            drain.setDaemon(true);
            drain.start();

            boolean exited = process.waitFor(15, TimeUnit.SECONDS);
            if (!exited) {
                process.destroyForcibly();
                throw new IOException("PowerShell SAPI generation timed out after 15 seconds.");
            }
            int exit = process.exitValue();
            if (exit != 0 || !Files.isRegularFile(wavFile) || Files.size(wavFile) < 44) {
                throw new IOException("PowerShell SAPI generation failed (exit=" + exit + ").");
            }
            status.accept("Windows 语音已准备好。");
            AudioDiagnosticLogger.note(context, "Windows SAPI voice WAV prepared: " + wavFile
                    + ", bytes=" + Files.size(wavFile));
            context.log("GameStartAlert 1.2.4: Windows SAPI voice WAV prepared.");
        } catch (Throwable error) {
            // Allow another attempt if the user re-selects the voice option after a failure.
            started.set(false);
            status.accept("Windows 语音准备失败：" + error.getMessage());
            AudioDiagnosticLogger.note(context, "Windows SAPI voice preparation failed: " + error);
            try {
                context.log("GameStartAlert 1.2.4: unable to prepare Windows SAPI voice WAV.", error);
            } catch (Throwable ignored) {}
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("windows");
    }
}
