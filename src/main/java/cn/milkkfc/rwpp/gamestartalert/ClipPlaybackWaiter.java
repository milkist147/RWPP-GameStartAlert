package cn.milkkfc.rwpp.gamestartalert;

import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Waits for the asynchronous Java Sound Clip lifecycle using LineEvent events.
 * Do not use Clip.isRunning() immediately after Clip.start() as a completion
 * test: some mixers report false until their asynchronous START event arrives.
 */
final class ClipPlaybackWaiter implements LineListener {
    private static final long START_EVENT_TIMEOUT_MS = 5_000L;
    private static final long MIN_PLAYBACK_TIMEOUT_MS = 30_000L;
    private static final long PLAYBACK_TIMEOUT_PADDING_MS = 10_000L;
    private static final double MIN_COMPLETION_RATIO = 0.98d;

    private final CountDownLatch startEvent = new CountDownLatch(1);
    private final CountDownLatch stopEvent = new CountDownLatch(1);
    private final AtomicBoolean startSeen = new AtomicBoolean(false);
    private final AtomicBoolean stopSeen = new AtomicBoolean(false);
    private final AtomicLong startNanos = new AtomicLong(0L);
    private final Consumer<String> logger;

    ClipPlaybackWaiter(Consumer<String> logger) {
        this.logger = logger == null ? ignored -> { } : logger;
    }

    @Override
    public void update(LineEvent event) {
        logger.accept("Clip line event: " + event.getType()
                + ", framePosition=" + event.getFramePosition()
                + ", lineInfo=" + event.getLine().getLineInfo());

        if (event.getType() == LineEvent.Type.START) {
            if (startSeen.compareAndSet(false, true)) {
                startNanos.set(System.nanoTime());
                startEvent.countDown();
                // Preserve a STOP event even if a mixer dispatches callbacks
                // unusually quickly and the STOP callback arrives first.
                if (stopSeen.get()) {
                    stopEvent.countDown();
                }
            }
        } else if (event.getType() == LineEvent.Type.STOP) {
            stopSeen.set(true);
            if (startSeen.get()) {
                stopEvent.countDown();
            }
        }
    }

    void startAndWait(Clip clip) throws IOException, InterruptedException {
        long requestedAt = System.nanoTime();
        logger.accept("STAGE: Clip.start(); waiting for asynchronous START event.");
        clip.start();
        logger.accept("Clip.start() returned; immediate running=" + clip.isRunning()
                + ", active=" + clip.isActive()
                + ". A false state here is not treated as playback completion.");

        if (!startEvent.await(START_EVENT_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            throw new IOException("Clip did not emit a START event within "
                    + START_EVENT_TIMEOUT_MS + " ms after start(). isOpen=" + clip.isOpen()
                    + ", running=" + clip.isRunning() + ", active=" + clip.isActive());
        }

        long actualStartNanos = startNanos.get();
        long startDelayMs = TimeUnit.NANOSECONDS.toMillis(actualStartNanos - requestedAt);
        logger.accept("Clip START event received; asynchronous start delay=" + startDelayMs + " ms.");

        long durationUs = Math.max(0L, clip.getMicrosecondLength());
        long timeoutMs = Math.max(MIN_PLAYBACK_TIMEOUT_MS,
                TimeUnit.MICROSECONDS.toMillis(durationUs) + PLAYBACK_TIMEOUT_PADDING_MS);
        logger.accept("Waiting for natural STOP event; expectedDurationUs=" + durationUs
                + ", timeoutMs=" + timeoutMs + ".");

        if (!stopEvent.await(timeoutMs, TimeUnit.MILLISECONDS)) {
            throw new IOException("Clip did not emit a STOP event within " + timeoutMs
                    + " ms. framePosition=" + clip.getLongFramePosition()
                    + ", frameLength=" + clip.getFrameLength()
                    + ", microsecondPosition=" + clip.getMicrosecondPosition()
                    + ", microsecondLength=" + durationUs
                    + ", running=" + clip.isRunning() + ", active=" + clip.isActive());
        }

        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - actualStartNanos);
        long framePosition = clip.getLongFramePosition();
        long frameLength = clip.getFrameLength();
        long positionUs = clip.getMicrosecondPosition();
        logger.accept("Clip STOP event received; elapsedSinceStartMs=" + elapsedMs
                + ", framePosition=" + framePosition + "/" + frameLength
                + ", microsecondPosition=" + positionUs + "/" + durationUs
                + ", running=" + clip.isRunning() + ", active=" + clip.isActive());

        if (frameLength > 0L) {
            long minimumFramePosition = (long) Math.floor(frameLength * MIN_COMPLETION_RATIO);
            if (framePosition < minimumFramePosition) {
                throw new IOException("Clip emitted STOP before reaching the end of the audio. "
                        + "framePosition=" + framePosition + ", frameLength=" + frameLength
                        + ", requiredAtLeast=" + minimumFramePosition + ".");
            }
        } else if (durationUs > 0L) {
            long minimumPositionUs = (long) (durationUs * MIN_COMPLETION_RATIO);
            if (positionUs < minimumPositionUs) {
                throw new IOException("Clip emitted STOP before reaching the end of the audio. "
                        + "microsecondPosition=" + positionUs + ", microsecondLength=" + durationUs
                        + ", requiredAtLeast=" + minimumPositionUs + ".");
            }
        }

        logger.accept("PCM clip playback completed naturally after " + elapsedMs
                + " ms; Clip reached the end of the audio.");
    }
}
