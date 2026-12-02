package org.cdev.uhc.spawn;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/**
 * Validated configuration for the random spawn spread performed when a match starts.
 *
 * @param worldName   world used for the spread; empty selects the first overworld
 * @param centerX     center X of the spawn square
 * @param centerZ     center Z of the spawn square
 * @param radius      half-size of the spawn square (2000 for a 4000x4000 area)
 * @param minDistance minimum distance in blocks between two players' spawn points
 * @param maxAttempts candidate attempts per player before the separation is relaxed
 */
public record SpawnConfig(
    String worldName,
    int centerX,
    int centerZ,
    int radius,
    int minDistance,
    int maxAttempts
) {

    public static final int DEFAULT_CENTER_X = 0;
    public static final int DEFAULT_CENTER_Z = 0;
    public static final int DEFAULT_RADIUS = 2000;
    public static final int DEFAULT_MIN_DISTANCE = 200;
    public static final int DEFAULT_MAX_ATTEMPTS = 64;

    private static final String WORLD_PATH = "spawn.world";
    private static final String CENTER_X_PATH = "spawn.center-x";
    private static final String CENTER_Z_PATH = "spawn.center-z";
    private static final String RADIUS_PATH = "spawn.radius";
    private static final String MIN_DISTANCE_PATH = "spawn.min-distance";
    private static final String MAX_ATTEMPTS_PATH = "spawn.max-attempts";

    public SpawnConfig {
        worldName = worldName == null ? "" : worldName.trim();
        if (radius <= 0) {
            throw new IllegalArgumentException("radius must be positive: " + radius);
        }
        if (minDistance < 0) {
            throw new IllegalArgumentException("minDistance must not be negative: " + minDistance);
        }
        if (maxAttempts <= 0) {
            throw new IllegalArgumentException("maxAttempts must be positive: " + maxAttempts);
        }
    }

    /**
     * Returns the default RF-04 spread: a 4000x4000 square centered on (0,0)
     * with 200 blocks of separation between players.
     *
     * @return default {@link SpawnConfig}
     */
    public static SpawnConfig defaults() {
        return new SpawnConfig(
            "",
            DEFAULT_CENTER_X,
            DEFAULT_CENTER_Z,
            DEFAULT_RADIUS,
            DEFAULT_MIN_DISTANCE,
            DEFAULT_MAX_ATTEMPTS
        );
    }

    /**
     * Loads and validates the spawn configuration from {@code config.yml}.
     *
     * @param config the root configuration section (typically {@code plugin.getConfig()})
     * @return validated {@link SpawnConfig}
     */
    public static SpawnConfig fromConfig(ConfigurationSection config) {
        Objects.requireNonNull(config, "config");
        return new SpawnConfig(
            config.getString(WORLD_PATH, ""),
            readInt(config, CENTER_X_PATH, DEFAULT_CENTER_X),
            readInt(config, CENTER_Z_PATH, DEFAULT_CENTER_Z),
            readInt(config, RADIUS_PATH, DEFAULT_RADIUS),
            readInt(config, MIN_DISTANCE_PATH, DEFAULT_MIN_DISTANCE),
            readInt(config, MAX_ATTEMPTS_PATH, DEFAULT_MAX_ATTEMPTS)
        );
    }

    private static int readInt(ConfigurationSection config, String path, int defaultValue) {
        if (!config.contains(path)) {
            return defaultValue;
        }
        if (!config.isInt(path)) {
            throw new IllegalArgumentException(path + " must be an integer");
        }
        return config.getInt(path);
    }
}
