package org.cdev.uhc.game;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Single central one-second clock that triggers timed UHC phase milestones.
 */
final class MatchClock {

    private final TimerConfig config;
    private final TickScheduler scheduler;
    private final Consumer<GameState> onPhaseReached;

    private TickScheduler.CancelableTask activeTask;
    private int elapsedSeconds;
    private boolean graceEnded;
    private boolean borderStarted;

    MatchClock(TimerConfig config, TickScheduler scheduler, Consumer<GameState> onPhaseReached) {
        this.config = Objects.requireNonNull(config, "config");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.onPhaseReached = Objects.requireNonNull(onPhaseReached, "onPhaseReached");
    }

    synchronized void start() {
        stop();
        elapsedSeconds = 0;
        graceEnded = false;
        borderStarted = false;
        activeTask = Objects.requireNonNull(
            scheduler.scheduleRepeatingPerSecond(this::tick),
            "scheduled task"
        );
    }

    synchronized void stop() {
        if (activeTask != null) {
            TickScheduler.CancelableTask task = activeTask;
            activeTask = null;
            task.cancel();
        }
    }

    synchronized int getElapsedSeconds() {
        return elapsedSeconds;
    }

    private void tick() {
        GameState reachedPhase = null;
        synchronized (this) {
            if (activeTask == null) {
                return;
            }
            elapsedSeconds++;
            if (!graceEnded && elapsedSeconds >= config.graceEndSeconds()) {
                graceEnded = true;
                reachedPhase = GameState.PVP;
            } else if (!borderStarted && elapsedSeconds >= config.borderStartSeconds()) {
                borderStarted = true;
                reachedPhase = GameState.SHRINKING;
            }
        }
        if (reachedPhase != null) {
            onPhaseReached.accept(reachedPhase);
        }
    }
}
