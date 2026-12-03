package org.cdev.uhc.rules;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExtraDropsConfigTest {

    @Test
    void defaultsToDoubleGoldAndOneExtraLeather() {
        ExtraDropsConfig config = ExtraDropsConfig.fromConfig(new YamlConfiguration());

        assertEquals(2, config.goldMultiplier());
        assertEquals(1, config.extraLeather());
    }

    @Test
    void readsConfiguredDropAmounts() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("drops.gold-multiplier", 3);
        yaml.set("drops.extra-leather", 2);

        ExtraDropsConfig config = ExtraDropsConfig.fromConfig(yaml);

        assertEquals(3, config.goldMultiplier());
        assertEquals(2, config.extraLeather());
    }

    @Test
    void rejectsInvalidDropAmounts() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("drops.gold-multiplier", 0);
        yaml.set("drops.extra-leather", -1);

        assertThrows(IllegalArgumentException.class, () -> ExtraDropsConfig.fromConfig(yaml));
    }
}
