package org.cdev.uhc.spawn;

import org.bukkit.entity.Player;

import java.util.function.Consumer;

/**
 * Spreads the online participants when a match starts.
 */
@FunctionalInterface
public interface PlayerSpawner {

    /**
     * Teleports online survival players to random, safe locations and invokes
     * {@code whenDone} on the server thread with the outcome.
     *
     * @param whenDone completion callback
     */
    void spreadOnlinePlayers(Consumer<SpawnReport> whenDone);

    /**
     * Teleports online survival players, invoking {@code onPlaced} for every player
     * right after a successful teleport and {@code whenDone} once all teleports settle.
     * Implementations that cannot report individual placements fall back to the
     * plain spread.
     *
     * @param onPlaced callback invoked on the server thread for each placed player
     * @param whenDone completion callback
     */
    default void spreadOnlinePlayers(Consumer<Player> onPlaced, Consumer<SpawnReport> whenDone) {
        spreadOnlinePlayers(whenDone);
    }
}
