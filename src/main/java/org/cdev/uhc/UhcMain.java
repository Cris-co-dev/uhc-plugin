package org.cdev.uhc;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.plugin.java.JavaPlugin;
import org.cdev.uhc.command.UhcCommand;
import org.cdev.uhc.game.BukkitTickScheduler;
import org.cdev.uhc.game.GameManager;
import org.cdev.uhc.game.GameState;
import org.cdev.uhc.game.TimerConfig;
import org.cdev.uhc.rules.PvpProtectionListener;
import org.cdev.uhc.rules.UhcRulesListener;
import org.cdev.uhc.spawn.MatchSpawner;
import org.cdev.uhc.spawn.SpawnConfig;

/**
 * Main plugin entry point for UHC.
 */
public final class UhcMain extends JavaPlugin {

    private static UhcMain instance;

    private GameManager gameManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        TimerConfig timerConfig = TimerConfig.fromConfig(getConfig());
        this.gameManager = new GameManager(
            timerConfig,
            new BukkitTickScheduler(this),
            this::handlePhaseTransition
        );
        UhcRulesListener rulesListener = new UhcRulesListener(
            message -> getServer().broadcast(message)
        );
        rulesListener.applyWorldRules(getServer().getWorlds());
        getServer().getPluginManager().registerEvents(rulesListener, this);
        getServer().getPluginManager().registerEvents(
            new PvpProtectionListener(this.gameManager),
            this
        );
        MatchSpawner matchSpawner = new MatchSpawner(this, SpawnConfig.fromConfig(getConfig()));
        registerCommand("uhc", "Administra la partida de UHC", new UhcCommand(this.gameManager, matchSpawner));
        getLogger().info("¡Plugin activado!");
    }

    @Override
    public void onDisable() {
        if (this.gameManager != null) {
            this.gameManager.shutdown();
        }
        instance = null;
        getLogger().info("Plugin desactivado");
    }

    private void handlePhaseTransition(GameState newState) {
        switch (newState) {
            case PVP -> {
                getServer().broadcast(Component.text(
                    "¡El periodo de gracia ha terminado! El PvP está activado.",
                    NamedTextColor.RED
                ));
                getLogger().info("Periodo de gracia finalizado: PvP activado.");
            }
            case SHRINKING -> {
                getServer().broadcast(Component.text(
                    "¡El borde del mundo ha comenzado a cerrarse!",
                    NamedTextColor.GOLD
                ));
                getLogger().info("Borde del mundo activado: fase SHRINKING.");
            }
            default -> {
                // No timed announcement for other transitions
            }
        }
    }

    /**
     * Returns the active plugin instance.
     *
     * @return the enabled {@link UhcMain} instance
     * @throws IllegalStateException if the plugin is not enabled
     */
    public static UhcMain getInstance() {
        if (instance == null) {
            throw new IllegalStateException("UhcMain is not enabled.");
        }
        return instance;
    }

    /**
     * Returns the match state manager for this plugin.
     *
     * @return the {@link GameManager} instance
     */
    public GameManager getGameManager() {
        return gameManager;
    }
}
