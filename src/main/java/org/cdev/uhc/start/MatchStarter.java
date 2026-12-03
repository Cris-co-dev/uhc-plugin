package org.cdev.uhc.start;

import java.util.function.Consumer;

/**
 * Orchestrates the match start: teleport and freeze players, run the countdown,
 * then unfreeze and enter grace.
 */
public interface MatchStarter {

    /**
     * Starts the match start sequence.
     *
     * @param listener receives the sequence events
     */
    void start(Consumer<StartEvent> listener);

    /**
     * Aborts a running start sequence and stops the match. During the countdown
     * the match returns to {@code WAITING}; during a running match it ends.
     *
     * @return {@code true} if an active match was stopped
     */
    boolean stop();
}
