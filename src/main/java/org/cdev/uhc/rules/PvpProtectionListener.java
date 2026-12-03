package org.cdev.uhc.rules;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.cdev.uhc.game.GameManager;
import org.cdev.uhc.game.GameState;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Cancels player-versus-player damage while the match is in its grace period.
 *
 * <p>Protection covers direct player attacks and projectiles fired by a player
 * (bow, crossbow, trident). Damage to or from non-players is never altered, and
 * once the match leaves {@link GameState#GRACE} PvP is allowed again.</p>
 */
public final class PvpProtectionListener implements Listener {

    private final Supplier<GameState> stateSupplier;

    /**
     * Creates a listener bound to a match manager's state.
     *
     * @param gameManager match manager
     */
    public PvpProtectionListener(GameManager gameManager) {
        this(Objects.requireNonNull(gameManager, "gameManager")::getState);
    }

    /**
     * Creates a listener that reads the match state from {@code stateSupplier}.
     *
     * @param stateSupplier supplies the current {@link GameState}
     */
    public PvpProtectionListener(Supplier<GameState> stateSupplier) {
        this.stateSupplier = Objects.requireNonNull(stateSupplier, "stateSupplier");
    }

    /**
     * Cancels damage between two players while the grace period is active.
     *
     * @param event the entity damage event
     */
    @EventHandler(ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (stateSupplier.get() != GameState.GRACE) {
            return;
        }
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        event.setCancelled(true);
    }

    private static Player resolveAttacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile
            && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }
}
