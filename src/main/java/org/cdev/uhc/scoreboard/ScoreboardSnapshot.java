package org.cdev.uhc.scoreboard;

import org.cdev.uhc.game.GameState;

import java.util.Objects;

/**
 * Immutable per-player snapshot rendered on the UHC sidebar scoreboard.
 *
 * @param elapsedSeconds elapsed match time in seconds
 * @param alivePlayers   number of alive players currently online
 * @param ownKills       kills scored by the viewing player in the current match
 * @param borderSize     current world border side length in blocks
 * @param state          current match state
 */
public record ScoreboardSnapshot(
    int elapsedSeconds,
    int alivePlayers,
    int ownKills,
    int borderSize,
    GameState state
) {

    public ScoreboardSnapshot {
        Objects.requireNonNull(state, "state");
    }
}
