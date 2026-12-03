package org.cdev.uhc.start;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StartConfigTest {

    @Test
    void defaultsMatchRf04b() {
        StartConfig defaults = StartConfig.defaults();

        assertEquals(10, defaults.countdownSeconds());
        assertEquals(30, defaults.teleportTimeoutSeconds());
    }

    @Test
    void loadsDefaultResourceConfigYml() throws Exception {
        try (InputStream stream = StartConfigTest.class.getResourceAsStream("/config.yml")) {
            assertNotNull(stream, "config.yml resource must exist");
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                new InputStreamReader(stream, StandardCharsets.UTF_8)
            );

            StartConfig config = StartConfig.fromConfig(yaml);
            assertEquals(10, config.countdownSeconds());
            assertEquals(30, config.teleportTimeoutSeconds());
        }
    }

    @Test
    void readsCustomValues() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("start.countdown-seconds", 5);
        yaml.set("start.teleport-timeout-seconds", 15);

        StartConfig config = StartConfig.fromConfig(yaml);

        assertEquals(5, config.countdownSeconds());
        assertEquals(15, config.teleportTimeoutSeconds());
    }

    @Test
    void rejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> new StartConfig(0, 30));
        assertThrows(IllegalArgumentException.class, () -> new StartConfig(10, 0));

        YamlConfiguration invalidType = new YamlConfiguration();
        invalidType.set("start.countdown-seconds", "diez");
        assertThrows(IllegalArgumentException.class, () -> StartConfig.fromConfig(invalidType));
    }
}
