package org.cdev.uhc.scoreboard;

import org.cdev.uhc.game.GameState;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks player-versus-player kills accumulated during the current match.
 */
public final class KillTracker {

    private final Map<UUID, Integer> killsByPlayer = new ConcurrentHashMap<>();

    /**
     * Records a kill for {@code killerId} when a match is actively underway.
     *
     * @param killerId killer player UUID, or {@code null} for non-player deaths
     * @param victimId victim player UUID
     * @param state    current match state
     */
    public void recordKill(UUID killerId, UUID victimId, GameState state) {
        if (killerId == null || state == null || !state.isActive() || state.isStarting()) {
            return;
        }
        if (killerId.equals(victimId)) {
            return;
        }
        killsByPlayer.merge(killerId, 1, Integer::sum);
    }

    /**
     * Returns the number of kills recorded for {@code playerId} in the current match.
     *
     * @param playerId player UUID
     * @return recorded kill count, or {@code 0} if none
     */
    public int getKills(UUID playerId) {
        if (playerId == null) {
            return 0;
        }
        return killsByPlayer.getOrDefault(playerId, 0);
    }

    /**
     * Clears all recorded kills (for example when starting a new match).
     */
    public void reset() {
        killsByPlayer.clear();
    }
}
