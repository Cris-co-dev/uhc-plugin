package org.cdev.uhc.spawn;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Plans random, safe spawn points inside the configured square while keeping
 * players at least {@link SpawnConfig#minDistance()} blocks apart.
 */
public final class RandomSpawnPlanner {

    /**
     * Loads the terrain column at the given block coordinates.
     */
    @FunctionalInterface
    public interface ColumnLoader {

        /**
         * Loads the column, generating the chunk asynchronously when necessary.
         *
         * @param x block X
         * @param z block Z
         * @return future completed with the column snapshot
         */
        CompletableFuture<SpawnColumn> load(int x, int z);
    }

    private final SpawnConfig config;
    private final ColumnLoader loader;
    private final SpawnCoordinateSource coordinateSource;

    public RandomSpawnPlanner(
        SpawnConfig config,
        ColumnLoader loader,
        SpawnCoordinateSource coordinateSource
    ) {
        this.config = Objects.requireNonNull(config, "config");
        this.loader = Objects.requireNonNull(loader, "loader");
        this.coordinateSource = Objects.requireNonNull(coordinateSource, "coordinateSource");
    }

    /**
     * Plans a spawn point for every player, in order.
     *
     * @param players player identifiers
     * @return future completed with the chosen points and any failures
     */
    public CompletableFuture<PlannedSpawns> plan(List<UUID> players) {
        Objects.requireNonNull(players, "players");
        List<SpawnPoint> chosen = new ArrayList<>();
        Map<UUID, SpawnPoint> points = new LinkedHashMap<>();
        List<UUID> relaxed = new ArrayList<>();
        List<UUID> failed = new ArrayList<>();
        CompletableFuture<PlannedSpawns> result = new CompletableFuture<>();
        planPlayer(players, 0, chosen, points, relaxed, failed, result);
        return result;
    }

    private void planPlayer(
        List<UUID> players,
        int index,
        List<SpawnPoint> chosen,
        Map<UUID, SpawnPoint> points,
        List<UUID> relaxed,
        List<UUID> failed,
        CompletableFuture<PlannedSpawns> result
    ) {
        if (index >= players.size()) {
            result.complete(new PlannedSpawns(points, relaxed, failed));
            return;
        }

        UUID player = players.get(index);
        findSpot(chosen, true)
            .thenCompose(point -> {
                if (point != null) {
                    return CompletableFuture.completedFuture(new Placement(point, false));
                }
                return findSpot(chosen, false)
                    .thenApply(relaxedPoint -> new Placement(relaxedPoint, true));
            })
            .whenComplete((placement, error) -> {
                if (error != null) {
                    result.completeExceptionally(error);
                    return;
                }
                if (placement.point() == null) {
                    failed.add(player);
                } else {
                    points.put(player, placement.point());
                    chosen.add(placement.point());
                    if (placement.relaxed()) {
                        relaxed.add(player);
                    }
                }
                planPlayer(players, index + 1, chosen, points, relaxed, failed, result);
            });
    }

    private CompletableFuture<SpawnPoint> findSpot(List<SpawnPoint> chosen, boolean enforceSeparation) {
        return findSpot(chosen, enforceSeparation, 0);
    }

    private CompletableFuture<SpawnPoint> findSpot(
        List<SpawnPoint> chosen,
        boolean enforceSeparation,
        int attempt
    ) {
        if (attempt >= config.maxAttempts()) {
            return CompletableFuture.completedFuture(null);
        }

        SpawnCoordinate coordinate = coordinateSource.next();
        CompletableFuture<SpawnColumn> columnFuture;
        try {
            columnFuture = loader.load(coordinate.x(), coordinate.z());
        } catch (RuntimeException error) {
            return findSpot(chosen, enforceSeparation, attempt + 1);
        }

        return columnFuture
            .handle((column, error) -> {
                if (error != null || column == null || !column.isSafe()) {
                    return null;
                }
                SpawnPoint point = column.toSpawnPoint();
                boolean acceptable = enforceSeparation
                    ? isFarEnough(point, chosen)
                    : !chosen.contains(point);
                if (!acceptable) {
                    return null;
                }
                return point;
            })
            .thenCompose(point -> point != null
                ? CompletableFuture.completedFuture(point)
                : findSpot(chosen, enforceSeparation, attempt + 1));
    }

    private boolean isFarEnough(SpawnPoint candidate, List<SpawnPoint> chosen) {
        long minimum = (long) config.minDistance() * config.minDistance();
        for (SpawnPoint existing : chosen) {
            if (candidate.squaredDistanceXZ(existing) < minimum) {
                return false;
            }
        }
        return true;
    }

    private record Placement(SpawnPoint point, boolean relaxed) {
    }
}
