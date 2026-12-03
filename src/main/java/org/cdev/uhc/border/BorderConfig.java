package org.cdev.uhc.border;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/**
 * Validated world border configuration.
 *
 * @param initialSize   border size applied when the match starts, in blocks per side
 * @param finalSize     border size once the shrink completes, in blocks per side
 * @param shrinkSeconds seconds the border takes to reach {@code finalSize}
 */
public record BorderConfig(int initialSize, int finalSize, int shrinkSeconds) {

    public static final int DEFAULT_INITIAL_SIZE = 4000;
    public static final int DEFAULT_FINAL_SIZE = 100;
    public static final int DEFAULT_SHRINK_SECONDS = 600;

    private static final String INITIAL_SIZE_PATH = "border.initial-size";
    private static final String FINAL_SIZE_PATH = "border.final-size";
    private static final String SHRINK_SECONDS_PATH = "border.shrink-seconds";

    public BorderConfig {
        if (initialSize <= 1) {
            throw new IllegalArgumentException(
                "initialSize must be greater than 1: " + initialSize
            );
        }
        if (finalSize <= 0) {
            throw new IllegalArgumentException("finalSize must be positive: " + finalSize);
        }
        if (finalSize >= initialSize) {
            throw new IllegalArgumentException(
                "finalSize (" + finalSize + ") must be smaller than initialSize (" + initialSize + ")"
            );
        }
        if (shrinkSeconds <= 0) {
            throw new IllegalArgumentException("shrinkSeconds must be positive: " + shrinkSeconds);
        }
        if (shrinkSeconds > Integer.MAX_VALUE / 20) {
            throw new IllegalArgumentException(
                "shrinkSeconds exceeds the WorldBorder tick limit: " + shrinkSeconds
            );
        }
    }

    /**
     * Returns the default border configuration (4000 to 100 over 600 seconds).
     *
     * @return default {@link BorderConfig}
     */
    public static BorderConfig defaults() {
        return new BorderConfig(
            DEFAULT_INITIAL_SIZE,
            DEFAULT_FINAL_SIZE,
            DEFAULT_SHRINK_SECONDS
        );
    }

    /**
     * Loads and validates the border configuration from {@code config.yml}.
     *
     * @param config the root configuration section (typically {@code plugin.getConfig()})
     * @return validated {@link BorderConfig}
     */
    public static BorderConfig fromConfig(ConfigurationSection config) {
        Objects.requireNonNull(config, "config");
        return new BorderConfig(
            readInt(config, INITIAL_SIZE_PATH, DEFAULT_INITIAL_SIZE),
            readInt(config, FINAL_SIZE_PATH, DEFAULT_FINAL_SIZE),
            readInt(config, SHRINK_SECONDS_PATH, DEFAULT_SHRINK_SECONDS)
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
