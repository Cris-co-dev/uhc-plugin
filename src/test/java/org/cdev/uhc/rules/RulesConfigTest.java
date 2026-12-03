package org.cdev.uhc.rules;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RulesConfigTest {

    @Test
    void defaultsKeepLocatorBarDisabledForever() {
        RulesConfig defaults = RulesConfig.defaults();

        assertFalse(defaults.locatorBarInPvp());
        assertEquals(defaults, RulesConfig.fromConfig(new YamlConfiguration()));
    }

    @Test
    void readsLocatorBarInPvpFromYaml() {
        YamlConfiguration enabledConfig = new YamlConfiguration();
        enabledConfig.set("rules.locator-bar-in-pvp", true);
        assertTrue(RulesConfig.fromConfig(enabledConfig).locatorBarInPvp());

        YamlConfiguration disabledConfig = new YamlConfiguration();
        disabledConfig.set("rules.locator-bar-in-pvp", false);
        assertFalse(RulesConfig.fromConfig(disabledConfig).locatorBarInPvp());
    }

    @Test
    void rejectsNonBooleanLocatorBarSetting() {
        YamlConfiguration invalid = new YamlConfiguration();
        invalid.set("rules.locator-bar-in-pvp", "yes");

        assertThrows(IllegalArgumentException.class, () -> RulesConfig.fromConfig(invalid));
    }
}
