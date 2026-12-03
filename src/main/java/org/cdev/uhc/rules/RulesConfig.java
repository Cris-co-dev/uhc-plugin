package org.cdev.uhc.rules;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/**
 * Validated gameplay rule toggles loaded from {@code config.yml}.
 *
 * @param locatorBarInPvp whether the locator bar gamerule is enabled once PvP begins
 */
public record RulesConfig(boolean locatorBarInPvp) {

    public static final boolean DEFAULT_LOCATOR_BAR_IN_PVP = false;

    private static final String LOCATOR_BAR_IN_PVP_PATH = "rules.locator-bar-in-pvp";

    /**
     * Returns the default rule configuration (locator bar disabled for the entire match).
     *
     * @return default {@link RulesConfig}
     */
    public static RulesConfig defaults() {
        return new RulesConfig(DEFAULT_LOCATOR_BAR_IN_PVP);
    }

    /**
     * Loads and validates rule settings from {@code config.yml}.
     *
     * @param config the root configuration section (typically {@code plugin.getConfig()})
     * @return validated {@link RulesConfig}
     */
    public static RulesConfig fromConfig(ConfigurationSection config) {
        Objects.requireNonNull(config, "config");
        if (!config.contains(LOCATOR_BAR_IN_PVP_PATH)) {
            return defaults();
        }
        if (!config.isBoolean(LOCATOR_BAR_IN_PVP_PATH)) {
            throw new IllegalArgumentException(LOCATOR_BAR_IN_PVP_PATH + " must be a boolean");
        }
        return new RulesConfig(config.getBoolean(LOCATOR_BAR_IN_PVP_PATH));
    }
}
