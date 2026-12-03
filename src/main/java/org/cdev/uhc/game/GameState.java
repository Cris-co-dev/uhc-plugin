package org.cdev.uhc.game;

import java.util.Optional;

/**
 * Ordered lifecycle states of a UHC match.
 */
public enum GameState {
    WAITING,
    STARTING,
    GRACE,
    PVP,
    SHRINKING,
    ENDED;

    /**
     * Returns the next state in the sequential match flow.
     *
     * @return the next {@link GameState}, or empty when {@link #ENDED}
     */
    public Optional<GameState> next() {
        return switch (this) {
            case WAITING -> Optional.of(STARTING);
            case STARTING -> Optional.of(GRACE);
            case GRACE -> Optional.of(PVP);
            case PVP -> Optional.of(SHRINKING);
            case SHRINKING -> Optional.of(ENDED);
            case ENDED -> Optional.empty();
        };
    }

    /**
     * Returns whether a match is currently starting or running.
     *
     * @return {@code true} for {@link #STARTING}, {@link #GRACE}, {@link #PVP}, and {@link #SHRINKING}
     */
    public boolean isActive() {
        return this == STARTING || this == GRACE || this == PVP || this == SHRINKING;
    }

    /**
     * Returns whether the match is in its pre-start countdown phase.
     *
     * @return {@code true} for {@link #STARTING}
     */
    public boolean isStarting() {
        return this == STARTING;
    }
}
