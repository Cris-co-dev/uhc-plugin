package org.cdev.uhc.game;

import org.cdev.uhc.border.BorderWarning;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Single central one-second clock that triggers timed UHC phase milestones
 * and the world border shrink notices.
 */
final class MatchClock {

    private final TimerConfig config;
    private final TickScheduler scheduler;
    private final Consumer<GameState> onPhaseReached;
    private final Consumer<BorderWarning> onBorderWarning;
    private final EnumSet<BorderWarning> pendingWarnings = EnumSet.allOf(BorderWarning.class);

    private TickScheduler.CancelableTask activeTask;
    private int elapsedSeconds;
    private boolean graceEnded;
    private boolean borderStarted;

    MatchClock(
        TimerConfig config,
        TickScheduler scheduler,
        Consumer<GameState> onPhaseReached,
        Consumer<BorderWarning> onBorderWarning
    ) {
        this.config = Objects.requireNonNull(config, "config");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.onPhaseReached = Objects.requireNonNull(onPhaseReached, "onPhaseReached");
        this.onBorderWarning = Objects.requireNonNull(onBorderWarning, "onBorderWarning");
    }

    synchronized void start() {
        stop();
        elapsedSeconds = 0;
        graceEnded = false;
        borderStarted = false;
        pendingWarnings.clear();
        pendingWarnings.addAll(EnumSet.allOf(BorderWarning.class));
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
        List<BorderWarning> warnings = null;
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
            if (!borderStarted && !pendingWarnings.isEmpty()) {
                for (BorderWarning warning : List.copyOf(pendingWarnings)) {
                    if (elapsedSeconds >= config.borderStartSeconds() - warning.secondsBefore()) {
                        pendingWarnings.remove(warning);
                        if (warnings == null) {
                            warnings = new ArrayList<>();
                        }
                        warnings.add(warning);
                    }
                }
            }
        }
        if (reachedPhase != null) {
            onPhaseReached.accept(reachedPhase);
        }
        if (warnings != null) {
            warnings.forEach(onBorderWarning);
        }
    }
}
