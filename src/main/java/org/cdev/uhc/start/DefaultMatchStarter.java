package org.cdev.uhc.start;

import org.bukkit.entity.Player;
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
 *
 * <p>Each start gets a monotonically increasing attempt token so a spread that
 * settles after a {@code /uhc stop} (or after a newer start) can never freeze a
 * player or drive the countdown of the current attempt.</p>
 */
public final class DefaultMatchStarter implements MatchStarter {

    private final GameManager gameManager;
    private final PlayerSpawner spawner;
    private final PlayerFreezer freezer;
    private final StartCountdown countdown;
    private final Runnable onStart;
    private final Runnable onStop;

    private long generation;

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
        this(gameManager, spawner, freezer, countdown, () -> {});
    }

    /**
     * Creates the starter.
     *
     * @param gameManager match state machine
     * @param spawner     teleport orchestrator
     * @param freezer     freeze registry shared with the listener
     * @param countdown   pre-match countdown
     * @param onStart     callback run once the match enters {@code STARTING}, before the spread
     */
    public DefaultMatchStarter(
        GameManager gameManager,
        PlayerSpawner spawner,
        PlayerFreezer freezer,
        StartCountdown countdown,
        Runnable onStart
    ) {
        this(gameManager, spawner, freezer, countdown, onStart, () -> {});
    }

    /**
     * Creates the starter.
     *
     * @param gameManager match state machine
     * @param spawner     teleport orchestrator
     * @param freezer     freeze registry shared with the listener
     * @param countdown   pre-match countdown
     * @param onStart     callback run once the match enters {@code STARTING}, before the spread
     * @param onStop      callback run after an active match is stopped or aborted
     */
    public DefaultMatchStarter(
        GameManager gameManager,
        PlayerSpawner spawner,
        PlayerFreezer freezer,
        StartCountdown countdown,
        Runnable onStart,
        Runnable onStop
    ) {
        this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
        this.spawner = Objects.requireNonNull(spawner, "spawner");
        this.freezer = Objects.requireNonNull(freezer, "freezer");
        this.countdown = Objects.requireNonNull(countdown, "countdown");
        this.onStart = Objects.requireNonNull(onStart, "onStart");
        this.onStop = Objects.requireNonNull(onStop, "onStop");
    }

    @Override
    public synchronized void start(Consumer<StartEvent> listener) {
        Objects.requireNonNull(listener, "listener");
        if (!gameManager.start()) {
            listener.accept(new StartEvent.AlreadyRunning(gameManager.getState().name()));
            return;
        }
        long attempt = ++generation;
        onStart.run();
        spawner.spreadOnlinePlayers(
            player -> handlePlaced(player, attempt),
            report -> handleSpreadComplete(report, listener, attempt)
        );
    }

    private synchronized void handlePlaced(Player player, long attempt) {
        if (attempt != generation) {
            return;
        }
        player.getInventory().clear();
        freezer.freeze(player);
    }

    private synchronized void handleSpreadComplete(
        SpawnReport report,
        Consumer<StartEvent> listener,
        long attempt
    ) {
        if (attempt != generation || !gameManager.isState(GameState.STARTING)) {
            // A stale spread from a stopped or superseded start must not touch
            // the current attempt.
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
        countdown.start(() -> finishStart(listener, attempt));
    }

    private synchronized void finishStart(Consumer<StartEvent> listener, long attempt) {
        if (attempt != generation) {
            return;
        }
        freezer.unfreezeAll();
        if (gameManager.transitionTo(GameState.GRACE)) {
            listener.accept(new StartEvent.MatchStarted());
        }
    }

    @Override
    public synchronized boolean stop() {
        generation++;
        countdown.cancel();
        freezer.unfreezeAll();
        boolean stopped = gameManager.stop();
        if (stopped) {
            onStop.run();
        }
        return stopped;
    }

    private void abort() {
        generation++;
        countdown.cancel();
        freezer.unfreezeAll();
        if (gameManager.isState(GameState.STARTING) && gameManager.stop()) {
            onStop.run();
        }
    }
}
