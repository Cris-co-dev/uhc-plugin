package org.cdev.uhc.spawn;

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
}
