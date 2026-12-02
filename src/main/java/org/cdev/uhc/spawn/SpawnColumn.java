package org.cdev.uhc.spawn;

/**
 * Snapshot of the terrain column evaluated for a spawn attempt.
 *
 * @param x                block X
 * @param z                block Z
 * @param blockY           Y of the highest solid block
 * @param solidSurface     whether the highest block is solid
 * @param liquidSurface    whether the highest block is water or lava
 * @param hazardousSurface whether the highest block damages players (cactus, magma, fire, ...)
 * @param solidBelow       whether the block below the surface is solid (no cave opening)
 * @param headClear        whether the two blocks above the surface are passable
 */
public record SpawnColumn(
    int x,
    int z,
    int blockY,
    boolean solidSurface,
    boolean liquidSurface,
    boolean hazardousSurface,
    boolean solidBelow,
    boolean headClear
) {

    /**
     * Returns whether a player can spawn on this column: firm, dry, non-hazardous
     * ground at the highest block with room for the player's body.
     *
     * @return {@code true} when the column is a safe spawn surface
     */
    public boolean isSafe() {
        return solidSurface
            && !liquidSurface
            && !hazardousSurface
            && solidBelow
            && headClear;
    }

    /**
     * Converts this column to the player's feet position.
     *
     * @return spawn point one block above the surface
     */
    public SpawnPoint toSpawnPoint() {
        return new SpawnPoint(x, blockY + 1, z);
    }
}
