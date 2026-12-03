package org.cdev.uhc.start;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/**
 * Validated configuration for the pre-start countdown and teleport wait.
 *
 * @param countdownSeconds       seconds shown in the start countdown
 * @param teleportTimeoutSeconds maximum wait per teleport before the player is dropped
 */
public record StartConfig(int countdownSeconds, int teleportTimeoutSeconds) {

    public static final int DEFAULT_COUNTDOWN_SECONDS = 10;
    public static final int DEFAULT_TELEPORT_TIMEOUT_SECONDS = 30;

    private static final String COUNTDOWN_PATH = "start.countdown-seconds";
    private static final String TIMEOUT_PATH = "start.teleport-timeout-seconds";

    public StartConfig {
        if (countdownSeconds <= 0) {
            throw new IllegalArgumentException(
                "countdownSeconds must be positive: " + countdownSeconds
            );
        }
        if (teleportTimeoutSeconds <= 0) {
            throw new IllegalArgumentException(
                "teleportTimeoutSeconds must be positive: " + teleportTimeoutSeconds
            );
        }
    }

    /**
     * Returns the default start configuration (10 s countdown, 30 s teleport timeout).
     *
     * @return default {@link StartConfig}
     */
    public static StartConfig defaults() {
        return new StartConfig(DEFAULT_COUNTDOWN_SECONDS, DEFAULT_TELEPORT_TIMEOUT_SECONDS);
    }

    /**
     * Loads and validates the start configuration from {@code config.yml}.
     *
     * @param config the root configuration section (typically {@code plugin.getConfig()})
     * @return validated {@link StartConfig}
     */
    public static StartConfig fromConfig(ConfigurationSection config) {
        Objects.requireNonNull(config, "config");
        return new StartConfig(
            readInt(config, COUNTDOWN_PATH, DEFAULT_COUNTDOWN_SECONDS),
            readInt(config, TIMEOUT_PATH, DEFAULT_TELEPORT_TIMEOUT_SECONDS)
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
