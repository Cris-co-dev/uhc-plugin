package org.cdev.uhc.game;

/**
 * Abstraction for scheduling a single one-second repeating clock task.
 */
@FunctionalInterface
public interface TickScheduler {

    /**
     * Schedules {@code tickTask} to execute once per second until cancelled.
     *
     * @param tickTask the per-second tick callback
     * @return a handle to cancel the scheduled repeating task
     */
    CancelableTask scheduleRepeatingPerSecond(Runnable tickTask);

    /**
     * Handle for a scheduled repeating task.
     */
    @FunctionalInterface
    interface CancelableTask {
        void cancel();
    }
}
