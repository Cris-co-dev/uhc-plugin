package org.cdev.uhc.spawn;

/**
 * Final spawn point in block coordinates; {@code y} is the player's feet level.
 *
 * @param x block X
 * @param y feet Y
 * @param z block Z
 */
public record SpawnPoint(int x, int y, int z) {

    /**
     * Returns the squared horizontal distance to another spawn point.
     *
     * @param other the other spawn point
     * @return squared distance on the XZ plane
     */
    public long squaredDistanceXZ(SpawnPoint other) {
        long dx = (long) x - other.x;
        long dz = (long) z - other.z;
        return dx * dx + dz * dz;
    }
}
