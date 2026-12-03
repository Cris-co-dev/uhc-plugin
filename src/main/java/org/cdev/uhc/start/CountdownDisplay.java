package org.cdev.uhc.start;

/**
 * Renders the pre-match countdown to the players.
 */
public interface CountdownDisplay {

    /**
     * Shows {@code secondsRemaining} seconds, including the final countdown sound.
     *
     * @param secondsRemaining seconds left before the match starts
     */
    void showCountdown(int secondsRemaining);

    /**
     * Shows the moment the match starts.
     */
    void showStart();
}
