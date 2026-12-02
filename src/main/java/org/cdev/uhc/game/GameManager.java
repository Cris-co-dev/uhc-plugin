package org.cdev.uhc.game;

import java.util.Objects;
import java.util.Optional;

/**
 * Manages the current {@link GameState} and enforces ordered match transitions.
 */
public final class GameManager {

    private volatile GameState state = GameState.WAITING;

    /**
     * Returns the current match state.
     *
     * @return the active {@link GameState}
     */
    public GameState getState() {
        return state;
    }

    /**
     * Checks whether the match is currently in the given state.
     *
     * @param expected the state to check against
     * @return {@code true} if the current state matches {@code expected}
     */
    public boolean isState(GameState expected) {
        Objects.requireNonNull(expected, "expected");
        return state == expected;
    }

    /**
     * Starts a new match by entering {@link GameState#GRACE}.
     * Allowed only when the current state is {@link GameState#WAITING} or {@link GameState#ENDED}.
     *
     * @return {@code true} if the match started; {@code false} if a match is already active
     */
    public synchronized boolean start() {
        if (state.isActive()) {
            return false;
        }
        state = GameState.GRACE;
        return true;
    }

    /**
     * Stops an active match by transitioning directly to {@link GameState#ENDED}.
     *
     * @return {@code true} if an active match was stopped; {@code false} otherwise
     */
    public synchronized boolean stop() {
        if (!state.isActive()) {
            return false;
        }
        state = GameState.ENDED;
        return true;
    }

    /**
     * Advances the match to the next state in sequential order.
     *
     * @return {@code true} if the state advanced; {@code false} if already {@link GameState#ENDED}
     */
    public synchronized boolean advance() {
        Optional<GameState> next = state.next();
        if (next.isEmpty()) {
            return false;
        }
        state = next.get();
        return true;
    }

    /**
     * Transitions to {@code target} only if it is the immediate next sequential state.
     *
     * @param target the desired next state
     * @return {@code true} if the transition succeeded; {@code false} otherwise
     */
    public synchronized boolean transitionTo(GameState target) {
        Objects.requireNonNull(target, "target");
        Optional<GameState> next = state.next();
        if (next.isEmpty() || next.get() != target) {
            return false;
        }
        state = target;
        return true;
    }
}
