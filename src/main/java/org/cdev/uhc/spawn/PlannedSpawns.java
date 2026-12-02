package org.cdev.uhc.spawn;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Result of planning spawn points for a set of players.
 *
 * @param points            chosen spawn point per player
 * @param relaxedSeparation players placed without satisfying the minimum distance
 * @param failed            players for which no safe column was found
 */
public record PlannedSpawns(
    Map<UUID, SpawnPoint> points,
    List<UUID> relaxedSeparation,
    List<UUID> failed
) {

    public PlannedSpawns {
        points = Collections.unmodifiableMap(new LinkedHashMap<>(points));
        relaxedSeparation = List.copyOf(relaxedSeparation);
        failed = List.copyOf(failed);
    }
}
