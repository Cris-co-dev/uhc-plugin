package org.cdev.uhc.border;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BorderConfigTest {

    @Test
    void defaultsMatchRf06() {
        BorderConfig defaults = BorderConfig.defaults();

        assertEquals(4000, defaults.initialSize());
        assertEquals(100, defaults.finalSize());
        assertEquals(600, defaults.shrinkSeconds());
    }

    @Test
    void loadsDefaultResourceConfigYml() throws Exception {
        try (InputStream stream = BorderConfigTest.class.getResourceAsStream("/config.yml")) {
            assertNotNull(stream, "config.yml resource must exist");
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                new InputStreamReader(stream, StandardCharsets.UTF_8)
            );

            BorderConfig config = BorderConfig.fromConfig(yaml);

            assertEquals(4000, config.initialSize());
            assertEquals(100, config.finalSize());
            assertEquals(600, config.shrinkSeconds());
        }
    }

    @Test
    void readsCustomValues() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("border.initial-size", 2000);
        yaml.set("border.final-size", 50);
        yaml.set("border.shrink-seconds", 120);

        BorderConfig config = BorderConfig.fromConfig(yaml);

        assertEquals(2000, config.initialSize());
        assertEquals(50, config.finalSize());
        assertEquals(120, config.shrinkSeconds());
    }

    @Test
    void rejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> new BorderConfig(0, 100, 600));
        assertThrows(IllegalArgumentException.class, () -> new BorderConfig(4000, 0, 600));
        assertThrows(IllegalArgumentException.class, () -> new BorderConfig(4000, 100, 0));
        assertThrows(
            IllegalArgumentException.class,
            () -> new BorderConfig(4000, 100, Integer.MAX_VALUE / 20 + 1)
        );
        assertThrows(IllegalArgumentException.class, () -> new BorderConfig(100, 4000, 600));
        assertThrows(IllegalArgumentException.class, () -> new BorderConfig(100, 100, 600));

        YamlConfiguration invalidType = new YamlConfiguration();
        invalidType.set("border.final-size", "cien");
        assertThrows(IllegalArgumentException.class, () -> BorderConfig.fromConfig(invalidType));
    }
}
