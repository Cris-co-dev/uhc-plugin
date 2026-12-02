package org.cdev.uhc.spawn;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnCoordinateSourceTest {

    @Test
    void staysWithinConfiguredSquare() {
        SpawnConfig config = new SpawnConfig("", 100, -50, 2000, 0, 1);
        SpawnCoordinateSource source = SpawnCoordinateSource.random(config, new Random(42));

        for (int i = 0; i < 10_000; i++) {
            SpawnCoordinate coordinate = source.next();
            assertTrue(coordinate.x() >= -1900 && coordinate.x() <= 2100);
            assertTrue(coordinate.z() >= -2050 && coordinate.z() <= 1950);
        }
    }
}
