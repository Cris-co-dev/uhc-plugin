package org.cdev.uhc.spawn;

import java.util.List;

/**
 * Outcome of a spawn spread, used to inform the command sender.
 *
 * @param requested         number of players considered
 * @param placed            number of players successfully teleported
 * @param relaxedSeparation number of players placed without the minimum distance
 * @param failedPlayers     players for which no safe column was found
 * @param teleportFailed    players whose teleport failed
 * @param error             fatal error message, or {@code null}
 */
public record SpawnReport(
    int requested,
    int placed,
    int relaxedSeparation,
    List<String> failedPlayers,
    List<String> teleportFailed,
    String error
) {

    public SpawnReport {
        failedPlayers = List.copyOf(failedPlayers);
        teleportFailed = List.copyOf(teleportFailed);
    }

    /**
     * Creates a report for a fatal spread error.
     *
     * @param requested number of players considered
     * @param error     error message
     * @return error report
     */
    public static SpawnReport error(int requested, String error) {
        return new SpawnReport(requested, 0, 0, List.of(), List.of(), error);
    }
}
