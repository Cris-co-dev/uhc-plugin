package org.cdev.uhc.rules;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.WorldLoadEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Enforces the base UHC rules for regeneration and player deaths.
 */
public final class UhcRulesListener implements Listener {

    private final Consumer<Component> broadcaster;
    private final BiConsumer<World, Boolean> naturalRegenerationSetter;
    private final Set<UUID> playersToKeepSpectating = new HashSet<>();

    public UhcRulesListener(Consumer<Component> broadcaster) {
        this(
            broadcaster,
            (world, enabled) -> world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, enabled)
        );
    }

    public UhcRulesListener(
        Consumer<Component> broadcaster,
        BiConsumer<World, Boolean> naturalRegenerationSetter
    ) {
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.naturalRegenerationSetter = Objects.requireNonNull(
            naturalRegenerationSetter,
            "naturalRegenerationSetter"
        );
    }

    /**
     * Disables natural regeneration in the currently loaded worlds.
     */
    public void applyWorldRules(List<World> worlds) {
        for (World world : worlds) {
            naturalRegenerationSetter.accept(world, false);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        naturalRegenerationSetter.accept(event.getWorld(), false);
    }

    @EventHandler
    public void onEntityRegainHealth(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        EntityRegainHealthEvent.RegainReason reason = event.getRegainReason();
        if (reason != EntityRegainHealthEvent.RegainReason.MAGIC
            && reason != EntityRegainHealthEvent.RegainReason.MAGIC_REGEN) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        broadcaster.accept(Component.text(
            "☠ " + player.getName() + " ha muerto.",
            NamedTextColor.RED
        ));
        event.deathMessage(null);
        playersToKeepSpectating.add(player.getUniqueId());
        player.setGameMode(GameMode.SPECTATOR);
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        if (playersToKeepSpectating.remove(event.getPlayer().getUniqueId())) {
            event.getPlayer().setGameMode(GameMode.SPECTATOR);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        playersToKeepSpectating.remove(event.getPlayer().getUniqueId());
    }
}
