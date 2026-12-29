package cn.milkkfc.rwpp.gamestartalert;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.Clip;
import javax.sound.sampled.Line;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Regression test for the 1.1.4 race: fake Clip.isRunning() remains false
 * immediately after start(), but START and STOP events arrive asynchronously.
 */
public final class VerifyClipPlaybackWait {
    private VerifyClipPlaybackWait() {
    }

    public static void main(String[] args) throws Exception {
        for (int i = 1; i <= 3; i++) {
            runOne(i);
        }
        System.out.println("Clip playback event-wait regression test: PASS (3/3)");
    }

    private static void runOne(int attempt) throws Exception {
        AtomicReference<LineListener> listener = new AtomicReference<>();
        AtomicLong framePosition = new AtomicLong(0L);
        AtomicLong lastEventFramePosition = new AtomicLong(0L);
        AudioFormat format = new AudioFormat(44_100f, 16, 2, true, false);
        Line.Info lineInfo = new Line.Info(Clip.class);

        InvocationHandler handler = (proxy, method, methodArgs) -> invokeFakeClip(
                proxy, method, methodArgs, listener, framePosition, lastEventFramePosition, format, lineInfo);
        Clip clip = (Clip) Proxy.newProxyInstance(
                Clip.class.getClassLoader(), new Class<?>[]{Clip.class}, handler);

        ClipPlaybackWaiter waiter = new ClipPlaybackWaiter(
                message -> System.out.println("[attempt " + attempt + "] " + message));
        clip.addLineListener(waiter);

        long before = System.nanoTime();
        waiter.startAndWait(clip);
        long elapsedMs = (System.nanoTime() - before) / 1_000_000L;
        if (elapsedMs < 150L) {
            throw new AssertionError("Attempt " + attempt + " returned too early: " + elapsedMs + " ms");
        }
        if (framePosition.get() != 44_100L || lastEventFramePosition.get() != 44_100L) {
            throw new AssertionError("Attempt " + attempt + " did not reach the simulated end position.");
        }
        System.out.println("Attempt " + attempt + ": waited " + elapsedMs
                + " ms despite isRunning() remaining false; PASS");
    }

    private static Object invokeFakeClip(Object proxy, Method method, Object[] args,
                                         AtomicReference<LineListener> listener,
                                         AtomicLong framePosition,
                                         AtomicLong lastEventFramePosition,
                                         AudioFormat format,
                                         Line.Info lineInfo) throws Throwable {
        return switch (method.getName()) {
            case "addLineListener" -> {
                listener.set((LineListener) args[0]);
                yield null;
            }
            case "start" -> {
                Thread worker = new Thread(() -> {
                    try {
                        Thread.sleep(80L);
                        LineListener current = listener.get();
                        if (current != null) {
                            current.update(new LineEvent((Line) proxy, LineEvent.Type.START, 0L));
                        }
                        Thread.sleep(180L);
                        framePosition.set(44_100L);
                        lastEventFramePosition.set(44_100L);
                        current = listener.get();
                        if (current != null) {
                            current.update(new LineEvent((Line) proxy, LineEvent.Type.STOP, 44_100L));
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }, "FakeClipEvents");
                worker.setDaemon(true);
                worker.start();
                yield null;
            }
            case "isRunning", "isActive" -> false;
            case "isOpen" -> true;
            case "getFrameLength" -> 44_100;
            case "getLongFramePosition" -> framePosition.get();
            case "getMicrosecondLength" -> 1_000_000L;
            case "getMicrosecondPosition" -> framePosition.get() * 1_000_000L / 44_100L;
            case "getLineInfo" -> lineInfo;
            case "getFormat" -> format;
            case "getControls" -> new javax.sound.sampled.Control[0];
            case "isControlSupported" -> false;
            case "getControl" -> throw new IllegalArgumentException("No controls in fake Clip");
            case "getLine" -> proxy;
            case "toString" -> "FakeClip";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> {
                Class<?> type = method.getReturnType();
                if (type == boolean.class) yield false;
                if (type == int.class) yield 0;
                if (type == long.class) yield 0L;
                if (type == float.class) yield 0.0f;
                if (type == double.class) yield 0.0d;
                yield null;
            }
        };
    }
}
