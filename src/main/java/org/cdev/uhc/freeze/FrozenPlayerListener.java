package org.cdev.uhc.freeze;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Objects;

/**
 * Locks frozen players in place: they may look around but cannot move, build,
 * interact or take damage while the match start countdown runs.
 */
public final class FrozenPlayerListener implements Listener {

    private final PlayerFreezer freezer;

    /**
     * Creates a listener backed by {@code freezer}.
     *
     * @param freezer the shared freeze registry
     */
    public FrozenPlayerListener(PlayerFreezer freezer) {
        this.freezer = Objects.requireNonNull(freezer, "freezer");
    }

    /**
     * Blocks position changes while preserving head rotation.
     *
     * @param event the move event
     */
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!freezer.isFrozen(event.getPlayer())) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
            Location locked = from.clone();
            locked.setYaw(to.getYaw());
            locked.setPitch(to.getPitch());
            event.setTo(locked);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (freezer.isFrozen(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (freezer.isFrozen(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (freezer.isFrozen(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (freezer.isFrozen(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && freezer.isFrozen(player)) {
            event.setCancelled(true);
        }
    }

    /**
     * Drops a quitting player from the frozen registry without leaving dangling state.
     *
     * @param event the quit event
     */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        freezer.unfreeze(event.getPlayer());
    }
}
