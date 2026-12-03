package org.cdev.uhc.start;

import org.cdev.uhc.spawn.SpawnReport;

/**
 * Events emitted while a match start sequence runs.
 */
public sealed interface StartEvent {

    /**
     * Every teleport settled and the countdown is now running.
     *
     * @param report           spawn spread outcome
     * @param countdownSeconds countdown length in seconds
     */
    record CountdownStarted(SpawnReport report, int countdownSeconds) implements StartEvent {
    }

    /**
     * The countdown reached zero, players were unfrozen, and the match entered grace.
     */
    record MatchStarted() implements StartEvent {
    }

    /**
     * The start sequence was aborted.
     *
     * @param reason human-readable reason
     */
    record Failed(String reason) implements StartEvent {
    }

    /**
     * The match could not start because one is already active.
     *
     * @param state current match state
     */
    record AlreadyRunning(String state) implements StartEvent {
    }
}
