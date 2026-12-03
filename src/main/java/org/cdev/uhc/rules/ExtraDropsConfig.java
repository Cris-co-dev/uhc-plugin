package org.cdev.uhc.rules;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/**
 * Configurable bonus drops for gold ore, apples, and leather-producing mobs.
 *
 * @param goldMultiplier multiplier applied to ordinary gold ore drops
 * @param appleMultiplier multiplier applied to the vanilla apple drop chance
 * @param extraLeather leather added to each supported mob's vanilla drops
 */
public record ExtraDropsConfig(int goldMultiplier, int appleMultiplier, int extraLeather) {

    public static final int DEFAULT_GOLD_MULTIPLIER = 2;
    public static final int DEFAULT_APPLE_MULTIPLIER = 2;
    public static final int DEFAULT_EXTRA_LEATHER = 1;

    public ExtraDropsConfig {
        if (goldMultiplier < 1) {
            throw new IllegalArgumentException("drops.gold-multiplier must be at least 1");
        }
        if (appleMultiplier < 1) {
            throw new IllegalArgumentException("drops.apple-multiplier must be at least 1");
        }
        if (extraLeather < 0) {
            throw new IllegalArgumentException("drops.extra-leather must not be negative");
        }
    }

    public static ExtraDropsConfig defaults() {
        return new ExtraDropsConfig(
            DEFAULT_GOLD_MULTIPLIER,
            DEFAULT_APPLE_MULTIPLIER,
            DEFAULT_EXTRA_LEATHER
        );
    }

    public static ExtraDropsConfig fromConfig(ConfigurationSection config) {
        Objects.requireNonNull(config, "config");
        int goldMultiplier = readInteger(config, "drops.gold-multiplier", DEFAULT_GOLD_MULTIPLIER);
        int appleMultiplier = readInteger(config, "drops.apple-multiplier", DEFAULT_APPLE_MULTIPLIER);
        int extraLeather = readInteger(config, "drops.extra-leather", DEFAULT_EXTRA_LEATHER);
        return new ExtraDropsConfig(goldMultiplier, appleMultiplier, extraLeather);
    }

    private static int readInteger(ConfigurationSection config, String path, int defaultValue) {
        if (!config.contains(path)) {
            return defaultValue;
        }
        if (!config.isInt(path)) {
            throw new IllegalArgumentException(path + " must be an integer");
        }
        return config.getInt(path);
    }
}
