package org.cdev.uhc.game;

import org.cdev.uhc.border.BorderWarning;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Manages the current {@link GameState}, enforces ordered match transitions,
 * and coordinates the optional central {@link MatchClock}.
 */
public final class GameManager {

    private final MatchClock clock;
    private final Consumer<GameState> onPhaseChanged;

    private volatile GameState state = GameState.WAITING;

    /**
     * Creates a match manager without an attached scheduler clock.
     */
    public GameManager() {
        this.clock = null;
        this.onPhaseChanged = ignored -> {};
    }

    /**
     * Creates a match manager driven by a single central {@link MatchClock}.
     *
     * @param timerConfig phase timing thresholds from configuration
     * @param scheduler   scheduler used to run the one-second repeating clock
     */
    public GameManager(TimerConfig timerConfig, TickScheduler scheduler) {
        this(timerConfig, scheduler, ignored -> {});
    }

    /**
     * Creates a match manager driven by a single central {@link MatchClock} and notifies
     * {@code onPhaseChanged} whenever the timer triggers a state transition.
     *
     * @param timerConfig    phase timing thresholds from configuration
     * @param scheduler      scheduler used to run the one-second repeating clock
     * @param onPhaseChanged callback invoked after a scheduled phase transition
     */
    public GameManager(
        TimerConfig timerConfig,
        TickScheduler scheduler,
        Consumer<GameState> onPhaseChanged
    ) {
        this(timerConfig, scheduler, onPhaseChanged, warning -> {});
    }

    /**
     * Creates a match manager driven by a single central {@link MatchClock} and notifies
     * {@code onPhaseChanged} whenever the timer triggers a state transition and
     * {@code onBorderWarning} when a border shrink notice is due.
     *
     * @param timerConfig     phase timing thresholds from configuration
     * @param scheduler       scheduler used to run the one-second repeating clock
     * @param onPhaseChanged  callback invoked after a scheduled phase transition
     * @param onBorderWarning callback invoked for each pre-shrink notice
     */
    public GameManager(
        TimerConfig timerConfig,
        TickScheduler scheduler,
        Consumer<GameState> onPhaseChanged,
        Consumer<BorderWarning> onBorderWarning
    ) {
        this.onPhaseChanged = Objects.requireNonNull(onPhaseChanged, "onPhaseChanged");
        Objects.requireNonNull(onBorderWarning, "onBorderWarning");
        this.clock = new MatchClock(
            timerConfig,
            scheduler,
            this::handleScheduledPhase,
            onBorderWarning
        );
    }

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
     * Starts a new match by entering {@link GameState#STARTING}. The central clock is
     * not started until the match enters {@link GameState#GRACE}.
     * Allowed only when the current state is {@link GameState#WAITING} or {@link GameState#ENDED}.
     *
     * @return {@code true} if the match started; {@code false} if a match is already active
     */
    public synchronized boolean start() {
        if (state.isActive()) {
            return false;
        }
        enterState(GameState.STARTING);
        return true;
    }

    /**
     * Stops the match. During {@link GameState#STARTING} the match returns to
     * {@link GameState#WAITING}; during any other active state it transitions to
     * {@link GameState#ENDED}.
     *
     * @return {@code true} if an active match was stopped; {@code false} otherwise
     */
    public synchronized boolean stop() {
        if (state == GameState.STARTING) {
            enterState(GameState.WAITING);
            return true;
        }
        if (!state.isActive()) {
            return false;
        }
        enterState(GameState.ENDED);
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
        enterState(next.get());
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
        enterState(target);
        return true;
    }

    /**
     * Cancels the central match clock if active (for example, on plugin shutdown).
     */
    public synchronized void shutdown() {
        if (clock != null) {
            clock.stop();
        }
    }

    /**
     * Returns elapsed seconds since the current match started, or {@code 0} without a clock.
     *
     * @return elapsed seconds on the central clock
     */
    public int getElapsedSeconds() {
        return clock != null ? clock.getElapsedSeconds() : 0;
    }

    private void enterState(GameState target) {
        state = target;
        if (target == GameState.GRACE && clock != null) {
            clock.start();
        } else if (!target.isActive()) {
            shutdown();
        }
    }

    private void handleScheduledPhase(GameState target) {
        boolean transitioned;
        synchronized (this) {
            transitioned = transitionTo(target);
        }
        if (transitioned) {
            onPhaseChanged.accept(target);
        }
    }
}
