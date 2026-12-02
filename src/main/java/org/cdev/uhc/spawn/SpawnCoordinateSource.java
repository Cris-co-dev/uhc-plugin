package org.cdev.uhc.spawn;

import java.util.Objects;
import java.util.Random;

/**
 * Produces candidate coordinates for spawn attempts.
 */
@FunctionalInterface
public interface SpawnCoordinateSource {

    /**
     * Returns the next candidate coordinate.
     *
     * @return candidate block coordinates
     */
    SpawnCoordinate next();

    /**
     * Creates a uniform random source over the configured square.
     *
     * @param config spawn configuration
     * @param random random generator
     * @return random coordinate source
     */
    static SpawnCoordinateSource random(SpawnConfig config, Random random) {
        Objects.requireNonNull(config, "config");
        Objects.requireNonNull(random, "random");
        int size = Math.multiplyExact(config.radius(), 2) + 1;
        int minX = config.centerX() - config.radius();
        int minZ = config.centerZ() - config.radius();
        return () -> new SpawnCoordinate(
            minX + random.nextInt(size),
            minZ + random.nextInt(size)
        );
    }
}
