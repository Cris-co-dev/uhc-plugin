package org.cdev.uhc.start;

import org.cdev.uhc.game.TickScheduler;

import java.util.Objects;

/**
 * One-second pre-match countdown driven by the shared {@link TickScheduler}.
 */
public final class StartCountdown {

    private final int totalSeconds;
    private final TickScheduler scheduler;
    private final CountdownDisplay display;

    private TickScheduler.CancelableTask activeTask;
    private int remainingSeconds;
    private Runnable onFinished;

    /**
     * Creates a countdown of {@code totalSeconds} seconds.
     *
     * @param totalSeconds positive countdown length
     * @param scheduler    scheduler used for the one-second ticks
     * @param display      countdown renderer
     */
    public StartCountdown(int totalSeconds, TickScheduler scheduler, CountdownDisplay display) {
        if (totalSeconds <= 0) {
            throw new IllegalArgumentException("totalSeconds must be positive: " + totalSeconds);
        }
        this.totalSeconds = totalSeconds;
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.display = Objects.requireNonNull(display, "display");
    }

    /**
     * Starts the countdown, replacing any running one, and invokes {@code onFinished}
     * once the countdown reaches zero.
     *
     * @param onFinished callback run after the last second elapses
     */
    public synchronized void start(Runnable onFinished) {
        Objects.requireNonNull(onFinished, "onFinished");
        cancelLocked();
        this.onFinished = onFinished;
        this.remainingSeconds = totalSeconds;
        display.showCountdown(totalSeconds);
        this.activeTask = Objects.requireNonNull(
            scheduler.scheduleRepeatingPerSecond(this::tick),
            "scheduled task"
        );
    }

    /**
     * Cancels the countdown without running the completion callback.
     */
    public synchronized void cancel() {
        cancelLocked();
    }

    /**
     * Returns the configured countdown length.
     *
     * @return total countdown seconds
     */
    public int totalSeconds() {
        return totalSeconds;
    }

    /**
     * Returns the seconds left, or {@code 0} when the countdown is not running.
     *
     * @return remaining seconds
     */
    public synchronized int remainingSeconds() {
        return activeTask == null ? 0 : remainingSeconds;
    }

    /**
     * Returns whether the countdown is currently ticking.
     *
     * @return {@code true} while counting down
     */
    public synchronized boolean isRunning() {
        return activeTask != null;
    }

    private void tick() {
        int toShow = -1;
        Runnable finished = null;
        synchronized (this) {
            if (activeTask == null) {
                return;
            }
            remainingSeconds--;
            if (remainingSeconds > 0) {
                toShow = remainingSeconds;
            } else {
                activeTask.cancel();
                activeTask = null;
                finished = onFinished;
                onFinished = null;
            }
        }
        if (toShow > 0) {
            display.showCountdown(toShow);
        }
        if (finished != null) {
            display.showStart();
            finished.run();
        }
    }

    private void cancelLocked() {
        if (activeTask != null) {
            activeTask.cancel();
            activeTask = null;
        }
        onFinished = null;
        remainingSeconds = 0;
    }
}
