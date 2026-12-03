package org.cdev.uhc.freeze;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Freezes players during the match start, remembering each player's original
 * gravity and invulnerability so they can be restored on unfreeze.
 */
public final class PlayerFreezer {

    private final Map<UUID, FrozenEntry> frozen = new ConcurrentHashMap<>();

    /**
     * Freezes {@code player} in place. Re-freezing an already frozen player is a no-op.
     *
     * @param player the player to freeze
     * @return {@code true} if the player was frozen by this call
     */
    public boolean freeze(Player player) {
        Objects.requireNonNull(player, "player");
        FrozenEntry entry = new FrozenEntry(
            player,
            player.hasGravity(),
            player.isInvulnerable()
        );
        if (frozen.putIfAbsent(player.getUniqueId(), entry) != null) {
            return false;
        }
        player.setGravity(false);
        player.setInvulnerable(true);
        player.setFallDistance(0.0f);
        player.setVelocity(new Vector(0, 0, 0));
        return true;
    }

    /**
     * Restores {@code player}'s original gravity and invulnerability.
     *
     * @param player the player to unfreeze
     * @return {@code true} if the player was frozen
     */
    public boolean unfreeze(Player player) {
        if (player == null) {
            return false;
        }
        FrozenEntry entry = frozen.remove(player.getUniqueId());
        if (entry == null) {
            return false;
        }
        restore(entry);
        return true;
    }

    /**
     * Unfreezes every tracked player.
     */
    public void unfreezeAll() {
        for (UUID playerId : List.copyOf(frozen.keySet())) {
            FrozenEntry entry = frozen.remove(playerId);
            if (entry != null) {
                restore(entry);
            }
        }
    }

    /**
     * Returns whether {@code player} is currently frozen.
     *
     * @param player the player to check
     * @return {@code true} if frozen
     */
    public boolean isFrozen(Player player) {
        return player != null && frozen.containsKey(player.getUniqueId());
    }

    /**
     * Returns whether the player with {@code playerId} is currently frozen.
     *
     * @param playerId the player UUID
     * @return {@code true} if frozen
     */
    public boolean isFrozen(UUID playerId) {
        return playerId != null && frozen.containsKey(playerId);
    }

    /**
     * Returns the number of currently frozen players.
     *
     * @return frozen player count
     */
    public int frozenCount() {
        return frozen.size();
    }

    private static void restore(FrozenEntry entry) {
        Player player = entry.player();
        player.setGravity(entry.gravity());
        player.setInvulnerable(entry.invulnerable());
    }

    private record FrozenEntry(Player player, boolean gravity, boolean invulnerable) {
    }
}
