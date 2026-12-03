package org.cdev.uhc.scoreboard;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.cdev.uhc.game.GameState;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Updates player scoreboards and match kill counts on join, quit, and death events.
 */
public final class ScoreboardListener implements Listener {

    private final UhcScoreboardService scoreboardService;
    private final KillTracker killTracker;
    private final Supplier<GameState> stateSupplier;

    /**
     * Creates the listener.
     *
     * @param scoreboardService scoreboard service to notify
     * @param killTracker       match kill tracker
     * @param stateSupplier     provides current {@link GameState}
     */
    public ScoreboardListener(
        UhcScoreboardService scoreboardService,
        KillTracker killTracker,
        Supplier<GameState> stateSupplier
    ) {
        this.scoreboardService = Objects.requireNonNull(scoreboardService, "scoreboardService");
        this.killTracker = Objects.requireNonNull(killTracker, "killTracker");
        this.stateSupplier = Objects.requireNonNull(stateSupplier, "stateSupplier");
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        scoreboardService.ensurePlayer(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        scoreboardService.removePlayer(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        if (killer != null) {
            killTracker.recordKill(killer.getUniqueId(), victim.getUniqueId(), stateSupplier.get());
        }
        scoreboardService.updateAll();
    }
}
