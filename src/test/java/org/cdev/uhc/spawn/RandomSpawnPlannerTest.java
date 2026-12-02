package org.cdev.uhc.spawn;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RandomSpawnPlannerTest {

    @Test
    void placesAllPlayersOnSafeColumns() {
        SpawnConfig config = new SpawnConfig("", 0, 0, 100, 20, 10);
        Queue<SpawnCoordinate> coordinates = queue(
            new SpawnCoordinate(-100, -100),
            new SpawnCoordinate(0, 0),
            new SpawnCoordinate(100, 100)
        );
        List<UUID> players = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        RandomSpawnPlanner planner = new RandomSpawnPlanner(
            config,
            (x, z) -> CompletableFuture.completedFuture(safeColumn(x, z)),
            coordinates::remove
        );

        PlannedSpawns planned = planner.plan(players).join();

        assertEquals(3, planned.points().size());
        assertTrue(planned.failed().isEmpty());
        assertTrue(planned.relaxedSeparation().isEmpty());
        assertEquals(players.get(0), planned.points().keySet().iterator().next());
    }

    @Test
    void skipsUnsafeColumns() {
        SpawnConfig config = new SpawnConfig("", 0, 0, 100, 0, 10);
        Queue<SpawnCoordinate> coordinates = queue(
            new SpawnCoordinate(0, 0),
            new SpawnCoordinate(5, 5)
        );
        UUID player = UUID.randomUUID();
        RandomSpawnPlanner planner = new RandomSpawnPlanner(
            config,
            (x, z) -> CompletableFuture.completedFuture(
                x == 0 && z == 0 ? unsafeColumn(x, z) : safeColumn(x, z)
            ),
            coordinates::remove
        );

        PlannedSpawns planned = planner.plan(List.of(player)).join();

        assertEquals(new SpawnPoint(5, 65, 5), planned.points().get(player));
    }

    @Test
    void enforcesMinimumDistanceBetweenPlayers() {
        SpawnConfig config = new SpawnConfig("", 0, 0, 1000, 100, 10);
        Queue<SpawnCoordinate> coordinates = queue(
            new SpawnCoordinate(0, 0),
            new SpawnCoordinate(10, 0),
            new SpawnCoordinate(200, 0)
        );
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        RandomSpawnPlanner planner = new RandomSpawnPlanner(
            config,
            (x, z) -> CompletableFuture.completedFuture(safeColumn(x, z)),
            coordinates::remove
        );

        PlannedSpawns planned = planner.plan(List.of(first, second)).join();

        SpawnPoint firstPoint = planned.points().get(first);
        SpawnPoint secondPoint = planned.points().get(second);
        assertTrue(firstPoint.squaredDistanceXZ(secondPoint) >= 100L * 100L);
        assertTrue(planned.relaxedSeparation().isEmpty());
    }

    @Test
    void relaxesSeparationWhenNoSpotCanMeetIt() {
        SpawnConfig config = new SpawnConfig("", 0, 0, 1000, 10_000, 1);
        Queue<SpawnCoordinate> coordinates = queue(
            new SpawnCoordinate(0, 0),
            new SpawnCoordinate(10, 0),
            new SpawnCoordinate(20, 0)
        );
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        RandomSpawnPlanner planner = new RandomSpawnPlanner(
            config,
            (x, z) -> CompletableFuture.completedFuture(safeColumn(x, z)),
            coordinates::remove
        );

        PlannedSpawns planned = planner.plan(List.of(first, second)).join();

        assertEquals(2, planned.points().size());
        assertEquals(List.of(second), planned.relaxedSeparation());
        assertTrue(planned.failed().isEmpty());
    }

    @Test
    void marksPlayerFailedWhenNoSafeColumnExists() {
        SpawnConfig config = new SpawnConfig("", 0, 0, 100, 0, 2);
        Queue<SpawnCoordinate> coordinates = queue(
            new SpawnCoordinate(0, 0),
            new SpawnCoordinate(1, 1),
            new SpawnCoordinate(2, 2),
            new SpawnCoordinate(3, 3)
        );
        UUID player = UUID.randomUUID();
        RandomSpawnPlanner planner = new RandomSpawnPlanner(
            config,
            (x, z) -> CompletableFuture.completedFuture(unsafeColumn(x, z)),
            coordinates::remove
        );

        PlannedSpawns planned = planner.plan(List.of(player)).join();

        assertTrue(planned.points().isEmpty());
        assertEquals(List.of(player), planned.failed());
    }

    @Test
    void retriesWhenColumnLoadFails() {
        SpawnConfig config = new SpawnConfig("", 0, 0, 100, 0, 2);
        Queue<SpawnCoordinate> coordinates = queue(
            new SpawnCoordinate(0, 0),
            new SpawnCoordinate(1, 1)
        );
        AtomicInteger calls = new AtomicInteger();
        UUID player = UUID.randomUUID();
        RandomSpawnPlanner planner = new RandomSpawnPlanner(
            config,
            (x, z) -> calls.incrementAndGet() == 1
                ? CompletableFuture.failedFuture(new IllegalStateException("chunk failed"))
                : CompletableFuture.completedFuture(safeColumn(x, z)),
            coordinates::remove
        );

        PlannedSpawns planned = planner.plan(List.of(player)).join();

        assertEquals(new SpawnPoint(1, 65, 1), planned.points().get(player));
        assertEquals(2, calls.get());
    }

    private static Queue<SpawnCoordinate> queue(SpawnCoordinate... coordinates) {
        Deque<SpawnCoordinate> deque = new ArrayDeque<>(List.of(coordinates));
        return deque;
    }

    private static SpawnColumn safeColumn(int x, int z) {
        return new SpawnColumn(x, z, 64, true, false, false, true, true);
    }

    private static SpawnColumn unsafeColumn(int x, int z) {
        return new SpawnColumn(x, z, 64, false, true, false, true, true);
    }
}
