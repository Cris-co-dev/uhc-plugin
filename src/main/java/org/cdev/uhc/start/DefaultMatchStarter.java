package org.cdev.uhc.start;

import org.cdev.uhc.freeze.PlayerFreezer;
import org.cdev.uhc.game.GameManager;
import org.cdev.uhc.game.GameState;
import org.cdev.uhc.spawn.PlayerSpawner;
import org.cdev.uhc.spawn.SpawnReport;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Default {@link MatchStarter}: spreads players while freezing each of them,
 * runs the countdown, and unfreezes everyone when grace begins.
 */
public final class DefaultMatchStarter implements MatchStarter {

    private final GameManager gameManager;
    private final PlayerSpawner spawner;
    private final PlayerFreezer freezer;
    private final StartCountdown countdown;

    /**
     * Creates the starter.
     *
     * @param gameManager match state machine
     * @param spawner     teleport orchestrator
     * @param freezer     freeze registry shared with the listener
     * @param countdown   pre-match countdown
     */
    public DefaultMatchStarter(
        GameManager gameManager,
        PlayerSpawner spawner,
        PlayerFreezer freezer,
        StartCountdown countdown
    ) {
        this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
        this.spawner = Objects.requireNonNull(spawner, "spawner");
        this.freezer = Objects.requireNonNull(freezer, "freezer");
        this.countdown = Objects.requireNonNull(countdown, "countdown");
    }

    @Override
    public synchronized void start(Consumer<StartEvent> listener) {
        Objects.requireNonNull(listener, "listener");
        if (!gameManager.start()) {
            listener.accept(new StartEvent.AlreadyRunning(gameManager.getState().name()));
            return;
        }
        spawner.spreadOnlinePlayers(
            freezer::freeze,
            report -> handleSpreadComplete(report, listener)
        );
    }

    private synchronized void handleSpreadComplete(SpawnReport report, Consumer<StartEvent> listener) {
        if (!gameManager.isState(GameState.STARTING)) {
            // The start was stopped while the spread was in flight; placements that
            // settled after the stop must not leave anyone frozen.
            freezer.unfreezeAll();
            return;
        }
        if (report.error() != null) {
            abort();
            listener.accept(new StartEvent.Failed(report.error()));
            return;
        }
        if (report.requested() > 0 && report.placed() == 0) {
            abort();
            listener.accept(new StartEvent.Failed(
                "No se pudo ubicar a ningún jugador; la partida no se inició."
            ));
            return;
        }
        listener.accept(new StartEvent.CountdownStarted(report, countdown.totalSeconds()));
        countdown.start(() -> finishStart(listener));
    }

    private synchronized void finishStart(Consumer<StartEvent> listener) {
        freezer.unfreezeAll();
        if (gameManager.transitionTo(GameState.GRACE)) {
            listener.accept(new StartEvent.MatchStarted());
        }
    }

    @Override
    public synchronized boolean stop() {
        countdown.cancel();
        freezer.unfreezeAll();
        return gameManager.stop();
    }

    private void abort() {
        countdown.cancel();
        freezer.unfreezeAll();
        if (gameManager.isState(GameState.STARTING)) {
            gameManager.stop();
        }
    }
}
