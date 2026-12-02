package org.cdev.uhc.spawn;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SpawnConfigTest {

    @Test
    void defaultsMatchRf04Area() {
        SpawnConfig defaults = SpawnConfig.defaults();

        assertEquals("", defaults.worldName());
        assertEquals(0, defaults.centerX());
        assertEquals(0, defaults.centerZ());
        assertEquals(2000, defaults.radius());
        assertEquals(200, defaults.minDistance());
        assertEquals(64, defaults.maxAttempts());
    }

    @Test
    void loadsDefaultResourceConfigYml() throws Exception {
        try (InputStream stream = SpawnConfigTest.class.getResourceAsStream("/config.yml")) {
            assertNotNull(stream, "config.yml resource must exist");
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                new InputStreamReader(stream, StandardCharsets.UTF_8)
            );

            SpawnConfig config = SpawnConfig.fromConfig(yaml);
            assertEquals("", config.worldName());
            assertEquals(2000, config.radius());
            assertEquals(200, config.minDistance());
            assertEquals(64, config.maxAttempts());
        }
    }

    @Test
    void readsCustomValues() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("spawn.world", "uhc_world");
        yaml.set("spawn.center-x", 100);
        yaml.set("spawn.center-z", -100);
        yaml.set("spawn.radius", 500);
        yaml.set("spawn.min-distance", 50);
        yaml.set("spawn.max-attempts", 10);

        SpawnConfig config = SpawnConfig.fromConfig(yaml);

        assertEquals("uhc_world", config.worldName());
        assertEquals(100, config.centerX());
        assertEquals(-100, config.centerZ());
        assertEquals(500, config.radius());
        assertEquals(50, config.minDistance());
        assertEquals(10, config.maxAttempts());
    }

    @Test
    void rejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> new SpawnConfig("", 0, 0, 0, 200, 64));
        assertThrows(IllegalArgumentException.class, () -> new SpawnConfig("", 0, 0, 2000, -1, 64));
        assertThrows(IllegalArgumentException.class, () -> new SpawnConfig("", 0, 0, 2000, 200, 0));

        YamlConfiguration invalidType = new YamlConfiguration();
        invalidType.set("spawn.radius", "grande");
        assertThrows(IllegalArgumentException.class, () -> SpawnConfig.fromConfig(invalidType));
    }
}
