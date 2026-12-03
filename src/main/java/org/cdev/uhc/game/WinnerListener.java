package org.cdev.uhc.game;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Ends an active match and announces its winner when one living player remains.
 */
public final class WinnerListener implements Listener {

    private final GameManager gameManager;
    private final Supplier<? extends Collection<? extends Player>> onlinePlayersSupplier;
    private final Consumer<Component> broadcaster;
    private final Runnable onMatchEnded;

    public WinnerListener(
        GameManager gameManager,
        Supplier<? extends Collection<? extends Player>> onlinePlayersSupplier,
        Consumer<Component> broadcaster,
        Runnable onMatchEnded
    ) {
        this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
        this.onlinePlayersSupplier = Objects.requireNonNull(onlinePlayersSupplier, "onlinePlayersSupplier");
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.onMatchEnded = Objects.requireNonNull(onMatchEnded, "onMatchEnded");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (gameManager.getState() == GameState.STARTING) {
            return;
        }
        announceWinnerIfOneRemains(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (gameManager.getState() == GameState.STARTING
            || event.getPlayer().getGameMode() != GameMode.SURVIVAL) {
            return;
        }
        announceWinnerIfOneRemains(event.getPlayer().getUniqueId());
    }

    private void announceWinnerIfOneRemains(UUID eliminatedPlayerId) {
        if (!gameManager.getState().isActive()) {
            return;
        }

        Player winner = null;
        for (Player player : onlinePlayersSupplier.get()) {
            if (!player.isOnline()
                || player.getUniqueId().equals(eliminatedPlayerId)
                || player.getGameMode() != GameMode.SURVIVAL) {
                continue;
            }
            if (winner != null) {
                return;
            }
            winner = player;
        }
        if (winner == null || !gameManager.stop()) {
            return;
        }

        broadcaster.accept(Component.text(
            "🏆 " + winner.getName() + " es el ganador de la partida.",
            NamedTextColor.GOLD
        ));
        onMatchEnded.run();
    }
}
