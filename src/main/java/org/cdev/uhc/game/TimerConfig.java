package org.cdev.uhc.game;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/**
 * Validated phase timing thresholds (in seconds) loaded from {@code config.yml}.
 *
 * @param graceEndSeconds    elapsed seconds until {@link GameState#PVP}
 * @param borderStartSeconds elapsed seconds until {@link GameState#SHRINKING}
 */
public record TimerConfig(int graceEndSeconds, int borderStartSeconds) {

    public static final int DEFAULT_GRACE_END_SECONDS = 30 * 60;
    public static final int DEFAULT_BORDER_START_SECONDS = 45 * 60;

    private static final String GRACE_END_PATH = "timers.grace-end-seconds";
    private static final String BORDER_START_PATH = "timers.border-start-seconds";

    public TimerConfig {
        if (graceEndSeconds <= 0) {
            throw new IllegalArgumentException("graceEndSeconds must be positive: " + graceEndSeconds);
        }
        if (borderStartSeconds <= graceEndSeconds) {
            throw new IllegalArgumentException(
                "borderStartSeconds (" + borderStartSeconds
                    + ") must be greater than graceEndSeconds (" + graceEndSeconds + ")"
            );
        }
    }

    /**
     * Returns the default match timing configuration (30 minutes grace, 45 minutes border).
     *
     * @return default {@link TimerConfig}
     */
    public static TimerConfig defaults() {
        return new TimerConfig(DEFAULT_GRACE_END_SECONDS, DEFAULT_BORDER_START_SECONDS);
    }

    /**
     * Loads and validates timer thresholds from a Bukkit configuration section.
     *
     * @param config the root configuration section (typically {@code plugin.getConfig()})
     * @return validated {@link TimerConfig}
     */
    public static TimerConfig fromConfig(ConfigurationSection config) {
        Objects.requireNonNull(config, "config");
        int graceEnd = readSeconds(config, GRACE_END_PATH, DEFAULT_GRACE_END_SECONDS);
        int borderStart = readSeconds(config, BORDER_START_PATH, DEFAULT_BORDER_START_SECONDS);
        return new TimerConfig(graceEnd, borderStart);
    }

    private static int readSeconds(ConfigurationSection config, String path, int defaultValue) {
        if (!config.contains(path)) {
            return defaultValue;
        }
        if (!config.isInt(path)) {
            throw new IllegalArgumentException(path + " must be an integer");
        }
        return config.getInt(path);
    }
}
