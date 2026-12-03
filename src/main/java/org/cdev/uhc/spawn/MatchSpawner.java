package org.cdev.uhc.spawn;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Spreads online survival players across the configured spawn area using
 * asynchronous chunk loading and non-blocking teleports.
 */
public final class MatchSpawner implements PlayerSpawner {

    private static final int DEFAULT_TELEPORT_TIMEOUT_SECONDS = 30;

    private final Plugin plugin;
    private final SpawnConfig config;
    private final Random random;
    private final int teleportTimeoutSeconds;

    public MatchSpawner(Plugin plugin, SpawnConfig config) {
        this(plugin, config, DEFAULT_TELEPORT_TIMEOUT_SECONDS, new Random());
    }

    public MatchSpawner(Plugin plugin, SpawnConfig config, int teleportTimeoutSeconds) {
        this(plugin, config, teleportTimeoutSeconds, new Random());
    }

    MatchSpawner(Plugin plugin, SpawnConfig config, int teleportTimeoutSeconds, Random random) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.config = Objects.requireNonNull(config, "config");
        this.random = Objects.requireNonNull(random, "random");
        if (teleportTimeoutSeconds <= 0) {
            throw new IllegalArgumentException(
                "teleportTimeoutSeconds must be positive: " + teleportTimeoutSeconds
            );
        }
        this.teleportTimeoutSeconds = teleportTimeoutSeconds;
    }

    @Override
    public void spreadOnlinePlayers(Consumer<SpawnReport> whenDone) {
        spreadOnlinePlayers(player -> {}, whenDone);
    }

    @Override
    public void spreadOnlinePlayers(Consumer<Player> onPlaced, Consumer<SpawnReport> whenDone) {
        Objects.requireNonNull(onPlaced, "onPlaced");
        Objects.requireNonNull(whenDone, "whenDone");

        World world = resolveWorld();
        if (world == null) {
            String message = config.worldName().isEmpty()
                ? "No se encontró un mundo normal para el spawn."
                : "No se encontró el mundo configurado: " + config.worldName();
            whenDone.accept(SpawnReport.error(0, message));
            return;
        }

        List<Player> participants = Bukkit.getOnlinePlayers().stream()
            .filter(player -> player.getGameMode() == GameMode.SURVIVAL)
            .map(player -> (Player) player)
            .toList();

        if (participants.isEmpty()) {
            whenDone.accept(new SpawnReport(0, 0, 0, List.of(), List.of(), null));
            return;
        }

        List<UUID> ids = participants.stream().map(Player::getUniqueId).toList();
        RandomSpawnPlanner planner = new RandomSpawnPlanner(
            config,
            new BukkitColumnLoader(plugin, world),
            SpawnCoordinateSource.random(config, random)
        );

        planner.plan(ids)
            .thenCompose(planned -> teleportAll(world, participants, planned, onPlaced))
            .whenComplete((report, error) -> {
                SpawnReport finalReport = error != null
                    ? SpawnReport.error(participants.size(), rootMessage(error))
                    : report;
                runOnMainThread(() -> whenDone.accept(finalReport));
            });
    }

    private World resolveWorld() {
        if (!config.worldName().isEmpty()) {
            return Bukkit.getWorld(config.worldName());
        }
        return Bukkit.getWorlds().stream()
            .filter(world -> world.getEnvironment() == World.Environment.NORMAL)
            .findFirst()
            .orElse(null);
    }

    private CompletableFuture<SpawnReport> teleportAll(
        World world,
        List<Player> participants,
        PlannedSpawns planned,
        Consumer<Player> onPlaced
    ) {
        Map<UUID, Player> playersById = new LinkedHashMap<>();
        for (Player player : participants) {
            playersById.put(player.getUniqueId(), player);
        }

        List<CompletableFuture<TeleportOutcome>> outcomes = new ArrayList<>();
        for (Map.Entry<UUID, SpawnPoint> entry : planned.points().entrySet()) {
            Player player = playersById.get(entry.getKey());
            SpawnPoint point = entry.getValue();
            Location location = new Location(world, point.x() + 0.5, point.y(), point.z() + 0.5);
            outcomes.add(player.teleportAsync(location)
                .orTimeout(teleportTimeoutSeconds, TimeUnit.SECONDS)
                .handle((success, error) -> new TeleportOutcome(
                    player.getName(),
                    error == null && Boolean.TRUE.equals(success)
                ))
                .thenApply(outcome -> {
                    if (outcome.success()) {
                        runOnMainThread(() -> {
                            player.setFallDistance(0.0f);
                            onPlaced.accept(player);
                        });
                    }
                    return outcome;
                }));
        }

        return CompletableFuture.allOf(outcomes.toArray(CompletableFuture[]::new))
            .thenApply(ignored -> {
                List<String> teleportFailed = new ArrayList<>();
                for (CompletableFuture<TeleportOutcome> outcome : outcomes) {
                    TeleportOutcome result = outcome.join();
                    if (!result.success()) {
                        teleportFailed.add(result.playerName());
                    }
                }

                List<String> relaxedNames = planned.relaxedSeparation().stream()
                    .map(id -> playersById.get(id).getName())
                    .toList();
                List<String> failedNames = planned.failed().stream()
                    .map(id -> playersById.get(id).getName())
                    .toList();
                int placed = planned.points().size() - teleportFailed.size();
                return new SpawnReport(
                    participants.size(),
                    placed,
                    relaxedNames.size(),
                    failedNames,
                    teleportFailed,
                    null
                );
            });
    }

    private void runOnMainThread(Runnable action) {
        if (Bukkit.isPrimaryThread()) {
            action.run();
        } else {
            plugin.getServer().getScheduler().runTask(plugin, action);
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message != null ? message : current.getClass().getSimpleName();
    }

    private record TeleportOutcome(String playerName, boolean success) {
    }
}
