package org.cdev.uhc.game;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TimerConfigTest {

    @Test
    void defaultsMatch30And45MinutesInSeconds() {
        TimerConfig defaults = TimerConfig.defaults();

        assertEquals(1800, defaults.graceEndSeconds());
        assertEquals(2700, defaults.borderStartSeconds());
    }

    @Test
    void loadsDefaultResourceConfigYml() throws Exception {
        try (InputStream stream = TimerConfigTest.class.getResourceAsStream("/config.yml")) {
            assertNotNull(stream, "config.yml resource must exist");
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                new InputStreamReader(stream, StandardCharsets.UTF_8)
            );

            TimerConfig config = TimerConfig.fromConfig(yaml);
            assertEquals(1800, config.graceEndSeconds());
            assertEquals(2700, config.borderStartSeconds());
        }
    }

    @Test
    void readsShortTestDurationsFromConfig() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("timers.grace-end-seconds", 30);
        yaml.set("timers.border-start-seconds", 45);

        TimerConfig config = TimerConfig.fromConfig(yaml);

        assertEquals(30, config.graceEndSeconds());
        assertEquals(45, config.borderStartSeconds());
    }

    @Test
    void rejectsInvalidDurations() {
        assertThrows(IllegalArgumentException.class, () -> new TimerConfig(0, 45));
        assertThrows(IllegalArgumentException.class, () -> new TimerConfig(-5, 45));
        assertThrows(IllegalArgumentException.class, () -> new TimerConfig(45, 45));
        assertThrows(IllegalArgumentException.class, () -> new TimerConfig(45, 30));

        YamlConfiguration invalidType = new YamlConfiguration();
        invalidType.set("timers.grace-end-seconds", "treinta");
        invalidType.set("timers.border-start-seconds", 45);
        assertThrows(IllegalArgumentException.class, () -> TimerConfig.fromConfig(invalidType));
    }
}
