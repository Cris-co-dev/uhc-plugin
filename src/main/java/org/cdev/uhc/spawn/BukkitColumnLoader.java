package org.cdev.uhc.spawn;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.plugin.Plugin;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Reads terrain columns from a Bukkit world using asynchronous chunk loading
 * and short main-thread block reads.
 */
final class BukkitColumnLoader implements RandomSpawnPlanner.ColumnLoader {

    private static final Set<Material> HAZARDOUS_SURFACES = EnumSet.of(
        Material.CACTUS,
        Material.MAGMA_BLOCK,
        Material.POWDER_SNOW,
        Material.SWEET_BERRY_BUSH,
        Material.FIRE,
        Material.SOUL_FIRE,
        Material.CAMPFIRE,
        Material.SOUL_CAMPFIRE
    );

    private final Plugin plugin;
    private final World world;

    BukkitColumnLoader(Plugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
    }

    @Override
    public CompletableFuture<SpawnColumn> load(int x, int z) {
        return world.getChunkAtAsync(x, z)
            .thenCompose(chunk -> onMainThread(() -> readColumn(x, z)));
    }

    private SpawnColumn readColumn(int x, int z) {
        Block surface = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Material type = surface.getType();
        boolean solid = type.isSolid();
        boolean liquid = surface.isLiquid();
        boolean hazardous = HAZARDOUS_SURFACES.contains(type);
        boolean solidBelow = surface.getRelative(BlockFace.DOWN).getType().isSolid();
        boolean headClear = surface.getRelative(BlockFace.UP).isPassable()
            && surface.getRelative(BlockFace.UP, 2).isPassable();
        return new SpawnColumn(x, z, surface.getY(), solid, liquid, hazardous, solidBelow, headClear);
    }

    private <T> CompletableFuture<T> onMainThread(Supplier<T> supplier) {
        CompletableFuture<T> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                future.complete(supplier.get());
            } catch (Throwable error) {
                future.completeExceptionally(error);
            }
        });
        return future;
    }
}
